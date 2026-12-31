package org.manazeak.manazeak.daos.library.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Removes unused catalogue entries after all track batches have been reconciled.
 * Random selections and thumbnail errors are derived data and do not establish usage.
 */
@Repository
@RequiredArgsConstructor
@Slf4j
public class LibraryCleanupDAO {

    private static final String SQL_DELETE_EMPTY_ALBUMS = """
            WITH empty_albums AS (
                SELECT album_id FROM album a WHERE NOT EXISTS (SELECT FROM track WHERE album_id = a.album_id)
            ), errors AS (
                DELETE FROM thumbnail_error USING empty_albums e WHERE thumbnail_error.album_id = e.album_id
            ), bios AS (
                DELETE FROM album_bio USING empty_albums e WHERE album_bio.album_id = e.album_id
            ), locations AS (
                DELETE FROM album_recording_location USING empty_albums e WHERE album_recording_location.album_id = e.album_id
            )
            DELETE FROM album USING empty_albums e WHERE album.album_id = e.album_id
            """;

    private static final String SQL_DELETE_UNUSED_ARTISTS = """
            WITH unused AS (
                SELECT artist_id FROM artist a
                WHERE a.bio_id IS NULL AND a.label_id IS NULL
                  AND NOT EXISTS (SELECT FROM album WHERE artist_id = a.artist_id)
                  AND NOT EXISTS (SELECT FROM band_member WHERE band_id = a.artist_id)
                  AND NOT EXISTS (SELECT FROM band_member WHERE member_id = a.artist_id)
                  AND NOT EXISTS (SELECT FROM track_band_artist WHERE artist_id = a.artist_id)
                  AND NOT EXISTS (SELECT FROM track_performer WHERE artist_id = a.artist_id)
                  AND NOT EXISTS (SELECT FROM track_composer WHERE artist_id = a.artist_id)
                  AND NOT EXISTS (SELECT FROM track_producer WHERE artist_id = a.artist_id)
                  AND NOT EXISTS (SELECT FROM track_arranger WHERE artist_id = a.artist_id)
                  AND NOT EXISTS (SELECT FROM track_engineer WHERE artist_id = a.artist_id)
                  AND NOT EXISTS (SELECT FROM track_lyricist WHERE artist_id = a.artist_id)
            ), errors AS (
                DELETE FROM thumbnail_error USING unused u WHERE thumbnail_error.artist_id = u.artist_id
            ), selections AS (
                DELETE FROM random_release_artist USING unused u WHERE random_release_artist.artist_id = u.artist_id
            )
            DELETE FROM artist USING unused u WHERE artist.artist_id = u.artist_id
            """;

    // Artists retained for credits or metadata should no longer appear as release artists.
    private static final String SQL_CLEAR_ARTIST_LOCATIONS = """
            UPDATE artist a SET location = NULL WHERE location IS NOT NULL
            AND NOT EXISTS (SELECT FROM album WHERE artist_id = a.artist_id)
            """;

    private static final String SQL_DELETE_UNUSED_GENRES = """
            WITH unused AS (
                SELECT genre_id FROM genre g WHERE NOT EXISTS (SELECT FROM track_genre WHERE genre_id = g.genre_id)
            ), errors AS (
                DELETE FROM thumbnail_error USING unused u WHERE thumbnail_error.genre_id = u.genre_id
            ), selections AS (
                DELETE FROM random_genre USING unused u WHERE random_genre.genre_id = u.genre_id
            )
            DELETE FROM genre USING unused u WHERE genre.genre_id = u.genre_id
            """;

    private static final String SQL_DELETE_UNUSED_LABELS = """
            WITH unused AS (
                SELECT label_id FROM label l
                WHERE NOT EXISTS (SELECT FROM album WHERE label_id = l.label_id)
                  AND NOT EXISTS (SELECT FROM artist WHERE label_id = l.label_id)
            ), errors AS (
                DELETE FROM thumbnail_error USING unused u WHERE thumbnail_error.label_id = u.label_id
            ), selections AS (
                DELETE FROM random_label USING unused u WHERE random_label.label_id = u.label_id
            )
            DELETE FROM label USING unused u WHERE label.label_id = u.label_id
            """;

    private static final String SQL_DELETE_UNUSED_RECORDING_LOCATIONS = """
            DELETE FROM recording_location r WHERE NOT EXISTS (
                SELECT FROM album_recording_location WHERE recording_location_id = r.recording_location_id
            )
            """;

    private final JdbcTemplate jdbcTemplate;

    /**
     * Remove albums first so their former artists, labels and locations can be removed in the same scan.
     *
     * @return whether the catalogue or the list of release artists changed
     */
    public boolean removeUnusedEntries() {
        int albums = jdbcTemplate.update(SQL_DELETE_EMPTY_ALBUMS);
        int artists = jdbcTemplate.update(SQL_DELETE_UNUSED_ARTISTS);
        int clearedLocations = jdbcTemplate.update(SQL_CLEAR_ARTIST_LOCATIONS);
        int genres = jdbcTemplate.update(SQL_DELETE_UNUSED_GENRES);
        int labels = jdbcTemplate.update(SQL_DELETE_UNUSED_LABELS);
        int locations = jdbcTemplate.update(SQL_DELETE_UNUSED_RECORDING_LOCATIONS);
        log.info("Removed {} empty albums, {} unused artists, {} genres, {} labels and {} recording locations",
                albums, artists, genres, labels, locations);
        return albums + artists + clearedLocations + genres + labels + locations > 0;
    }
}
