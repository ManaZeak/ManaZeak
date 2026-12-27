package org.manazeak.manazeak.daos.library.integration.track;

import org.manazeak.manazeak.constant.library.LibraryConstant;
import org.manazeak.manazeak.entity.dto.library.scan.IndexedTrack;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.manazeak.manazeak.constant.library.track.TrackLinkTableEnum;
import org.manazeak.manazeak.daos.library.integration.artist.IntegrationTrackAssociationSetter;
import org.manazeak.manazeak.entity.dto.library.integration.track.TrackIntegrationDto;
import org.springframework.data.util.Pair;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.*;

/**
 * Reads the track index and applies the track, playlist and album changes of a library scan.
 * The caller groups these operations in the same catalogue transaction.
 */
@Repository
public class TrackIntegrationDAO {

    private static final String SQL_TRACK_MERGE = """
            INSERT INTO track (track_id, title, disc_number, track_number, isrc, lyrics, duration, opus, subtitle, album_id,
                               location, bpm, is_mp3, mood, file_modified_ns, file_size)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (track_id) DO UPDATE SET title        = excluded.title,
                                                 disc_number  = excluded.disc_number,
                                                 track_number = excluded.track_number,
                                                 isrc         = excluded.isrc,
                                                 lyrics       = excluded.lyrics,
                                                 duration     = excluded.duration,
                                                 opus         = excluded.opus,
                                                 subtitle     = excluded.subtitle,
                                                 album_id     = excluded.album_id,
                                                 location     = excluded.location,
                                                 bpm          = excluded.bpm,
                                                 is_mp3       = excluded.is_mp3,
                                                 mood         = excluded.mood,
                                                 file_modified_ns = excluded.file_modified_ns,
                                                 file_size    = excluded.file_size
            """;

    private final JdbcTemplate jdbcTemplate;

    public TrackIntegrationDAO(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Reads all stored paths in one query, including artists whose folders have disappeared.
     * Each exact path must identify a single track so the scan can reuse its ID safely.
     *
     * @return a mutable index of the last successful import at each path
     * @throws MzkRuntimeException if multiple tracks share a path
     */
    public Map<String, IndexedTrack> loadTrackIndex() {
        Map<String, IndexedTrack> index = new HashMap<>();
        jdbcTemplate.query(connection -> {
            PreparedStatement statement = connection.prepareStatement("SELECT location, track_id, file_modified_ns, file_size FROM track");
            // Fetch rows in batches while building the index directly from the result set.
            statement.setFetchSize(LibraryConstant.SCAN_BUFFER_SIZE);
            return statement;
        }, rs -> {
            String path = rs.getString(1);
            IndexedTrack track = new IndexedTrack(rs.getLong(2), rs.getObject(3, Long.class), rs.getObject(4, Long.class));
            if (index.put(path, track) != null) {
                throw new MzkRuntimeException("Multiple tracks at the same path: " + path);
            }
        });
        return index;
    }

    /**
     * Removes confirmed missing tracks, including every occurrence in every playlist.
     * Recalculates the affected album totals even when no file required tag extraction.
     *
     * @param ids catalogue IDs whose absence was verified after the directory walk
     */
    public void removeMissingTracks(List<Long> ids) {
        // Use an array to avoid exceeding PostgreSQL's parameter limit for large deletions.
        Long[] removed = ids.toArray(Long[]::new);
        List<Long> playlists = jdbcTemplate.queryForList("""
                DELETE FROM playlist_track WHERE track_id = ANY (?) RETURNING playlist_id
                """, Long.class, (Object) removed);
        // Close gaps only in affected playlists. Keep surviving entries in their original order.
        if (!playlists.isEmpty()) {
            jdbcTemplate.update("""
                    UPDATE playlist_track pt SET rank = ordered.position
                    FROM (SELECT playlist_track_id, row_number() OVER (
                              PARTITION BY playlist_id ORDER BY rank, playlist_track_id) AS position
                          FROM playlist_track WHERE playlist_id = ANY (?)) ordered
                    WHERE pt.playlist_track_id = ordered.playlist_track_id AND pt.rank <> ordered.position
                    """, (Object) playlists.toArray(Long[]::new));
        }
        // Clear foreign key references before deleting the tracks and collecting their album IDs.
        jdbcTemplate.update("DELETE FROM moodbar_error WHERE track_id = ANY (?)", (Object) removed);
        deleteTracksAssociation(ids);
        List<Long> albums = jdbcTemplate.queryForList("""
                DELETE FROM track WHERE track_id = ANY (?) RETURNING album_id
                """, Long.class, (Object) removed);
        refreshAlbumTotals(albums);
        removeEmptyAlbums(albums);
    }

    /**
     * Removes empty albums unless they still have a biography or recording location.
     * Artists retain their credits when their last release disappears.
     *
     * @param albums IDs of albums that lost at least one track
     */
    private void removeEmptyAlbums(List<Long> albums) {
        // Preserve albums with independently maintained metadata.
        List<Long> empty = jdbcTemplate.queryForList("""
                SELECT album_id FROM album a WHERE album_id = ANY (?)
                AND NOT EXISTS (SELECT FROM track WHERE album_id = a.album_id)
                AND NOT EXISTS (SELECT FROM album_bio WHERE album_id = a.album_id)
                AND NOT EXISTS (SELECT FROM album_recording_location WHERE album_id = a.album_id)
                """, Long.class, (Object) albums.stream().distinct().toArray(Long[]::new));
        if (empty.isEmpty()) {
            return;
        }
        Long[] ids = empty.toArray(Long[]::new);
        jdbcTemplate.update("DELETE FROM thumbnail_error WHERE album_id = ANY (?)", (Object) ids);
        List<Long> artists = jdbcTemplate.queryForList("DELETE FROM album WHERE album_id = ANY (?) RETURNING artist_id",
                Long.class, (Object) ids);
        // Keep credits and biographies, but stop listing the artist as a release artist.
        jdbcTemplate.update("""
                UPDATE artist a SET location = NULL WHERE artist_id = ANY (?)
                AND NOT EXISTS (SELECT FROM album WHERE artist_id = a.artist_id)
                """, (Object) artists.toArray(Long[]::new));
    }

    /**
     * Recalculates duration from all tracks in each affected album, including unchanged
     * tracks omitted from the extraction batch. Explicit track and disc totals from tags
     * take precedence over counts derived from the files currently available.
     *
     * @param albums album IDs returned by the track merge or deletion
     */
    private void refreshAlbumTotals(List<Long> albums) {
        jdbcTemplate.update("""
                UPDATE album a SET (duration, total_track, disk_total) = (
                    SELECT COALESCE(sum(t.duration), 0),
                           CASE WHEN a.count_tracks THEN count(*) ELSE a.total_track END,
                           CASE WHEN a.count_discs THEN count(DISTINCT t.disc_number) ELSE a.disk_total END
                    FROM track t WHERE t.album_id = a.album_id
                )
                WHERE a.album_id = ANY (?)
                """, (Object) albums.stream().distinct().toArray(Long[]::new));
    }

    /**
     * Collects links between a track and its artists, genres or musical keys.
     *
     * @param trackId      ID of the track being linked
     * @param artistsIds   IDs of the related entities
     * @param associations destination for the pairs to insert
     */
    private static void addPairsAssociation(Long trackId, Set<Long> artistsIds, ArrayList<Pair<Long, Long>> associations) {
        if (artistsIds == null) {
            return;
        }
        for (Long artistId : artistsIds) {
            if (artistId != null) {
                associations.add(Pair.of(trackId, artistId));
            }
        }
    }

    /**
     * Inserts new tracks and updates existing tracks by ID before refreshing their albums.
     *
     * @param tracks The information about the scanned tracks.
     */
    public void mergeTracks(List<TrackIntegrationDto> tracks) {
        // Store the file attributes together with the tags so a failed import stays eligible for retry.
        jdbcTemplate.batchUpdate(SQL_TRACK_MERGE, new TrackIntegrationUpsertSetter(tracks));
        refreshAlbumTotals(tracks.stream().map(TrackIntegrationDto::getAlbumId).toList());
    }

    /**
     * Clears associations derived from audio tags in bounded batches.
     * Playlist membership is handled separately when a track actually disappears.
     *
     * @param trackIds The list of track ids.
     */
    public void deleteTracksAssociation(List<Long> trackIds) {
        for (int i = 0; i < trackIds.size(); i += LibraryConstant.SCAN_BUFFER_SIZE) {
            int end = Math.min(i + LibraryConstant.SCAN_BUFFER_SIZE, trackIds.size());
            Object[] batch = trackIds.subList(i, end).toArray();
            // Generate the placeholders for the actual batch length, including the final partial batch.
            for (TrackLinkTableEnum link : TrackLinkTableEnum.values()) {
                jdbcTemplate.update(link.getDeleteRequestWithParams(batch.length), batch);
            }
        }
    }

    /**
     * Associate the track with the other elements of the application.
     *
     * @param tracks The information about the tracks to be inserted in the database.
     */
    public void associateTracksToElements(List<TrackIntegrationDto> tracks) {
        Map<TrackLinkTableEnum, ArrayList<Pair<Long, Long>>> associations = new EnumMap<>(TrackLinkTableEnum.class);
        // Filling the map with empty lists.
        for (TrackLinkTableEnum link : TrackLinkTableEnum.values()) {
            associations.put(link, new ArrayList<>());
        }
        // Generating the list of association for the different tables.
        for (TrackIntegrationDto track : tracks) {
            Long trackId = track.getTrackId();
            addPairsAssociation(trackId, track.getLyricistIds(), associations.get(TrackLinkTableEnum.LYRICIST));
            addPairsAssociation(trackId, track.getEngineerIds(), associations.get(TrackLinkTableEnum.ENGINEER));
            addPairsAssociation(trackId, track.getArrangerIds(), associations.get(TrackLinkTableEnum.ARRANGER));
            addPairsAssociation(trackId, track.getProducerIds(), associations.get(TrackLinkTableEnum.PRODUCER));
            addPairsAssociation(trackId, track.getPerformerIds(), associations.get(TrackLinkTableEnum.PERFORMER));
            addPairsAssociation(trackId, track.getComposerIds(), associations.get(TrackLinkTableEnum.COMPOSER));
            addPairsAssociation(trackId, track.getArtistIds(), associations.get(TrackLinkTableEnum.ARTIST));
            addPairsAssociation(trackId, track.getGenreIds(), associations.get(TrackLinkTableEnum.GENRE));
            addPairsAssociation(trackId, track.getKeyIds(), associations.get(TrackLinkTableEnum.KEY));
        }

        // Inserting the data one table at a time.
        for (TrackLinkTableEnum link : TrackLinkTableEnum.values()) {
            IntegrationTrackAssociationSetter setter = new IntegrationTrackAssociationSetter(associations.get(link));
            jdbcTemplate.batchUpdate(link.getInsertRequest(), setter);
        }
    }
}
