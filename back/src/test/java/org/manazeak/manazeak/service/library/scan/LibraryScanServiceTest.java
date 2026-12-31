package org.manazeak.manazeak.service.library.scan;

import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.tag.FieldKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.manazeak.manazeak.AbstractManaZeakTest;
import org.manazeak.manazeak.constant.cache.CacheEnum;
import org.manazeak.manazeak.constant.library.LibraryConstant;
import org.manazeak.manazeak.constant.library.ScanStepEnum;
import org.manazeak.manazeak.entity.dto.library.artist.ArtistMinimalInfoDto;
import org.manazeak.manazeak.entity.dto.library.scan.LibraryScanResultDto;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.manazeak.manazeak.manager.library.AudioFileVisitor;
import org.manazeak.manazeak.manager.library.LibraryScanManager;
import org.manazeak.manazeak.manager.library.status.LibraryScanStatusManager;
import org.manazeak.manazeak.manager.library.thumbnail.ThumbnailManager;
import org.manazeak.manazeak.service.library.LibraryScanService;
import org.manazeak.manazeak.service.library.LibraryScanStatusService;
import org.manazeak.manazeak.service.library.LibrarySynchronizationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Exercises file discovery, tag extraction and database reconciliation across successive scans.
 * Tests that change the library work on temporary copies of the audio fixtures.
 */
class LibraryScanServiceTest extends AbstractManaZeakTest {

    @Autowired private LibrarySynchronizationService synchronizationService;
    @Autowired private LibraryScanManager manager;
    @Autowired private LibraryScanStatusManager status;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private LibraryScanStatusService scanStatus;
    @TempDir Path root;

    private Path fixtures;
    private LibraryScanService service;
    private ThumbnailManager thumbnails;

    /** Redirects the library to a fresh directory and isolates thumbnail generation. */
    @BeforeEach
    void prepareLibrary() {
        fixtures = LibraryConstant.LIBRARY_PATH;
        LibraryConstant.LIBRARY_PATH = root;
        thumbnails = mock(ThumbnailManager.class);
        // Run the async entry point on the test thread, inside the rollback-only test transaction.
        service = new LibraryScanService(manager, synchronizationService, thumbnails, status);
    }

    /**
     * Copies a tagged fixture into the temporary artist and album hierarchy.
     *
     * @param target path relative to the test library
     * @return the path used to look up the imported track
     * @throws IOException if the fixture or its destination is unavailable
     */
    private Path copy(String target) throws IOException {
        Path path = root.resolve(target);
        Files.createDirectories(path.getParent());
        String source = target.endsWith(".flac") ? "artist2/alb3/5.flac" : "artist1/alb1/1.mp3";
        return Files.copy(fixtures.resolve(source), path);
    }

    private void editTags(Path path, Map<FieldKey, String> changes) throws Exception {
        FileTime before = Files.getLastModifiedTime(path);
        AudioFile audio = AudioFileIO.read(path.toFile());
        for (var change : changes.entrySet()) {
            audio.getTag().setField(change.getKey(), change.getValue());
        }
        audio.commit();
        // A tag rewrite can reuse padding and finish within the filesystem's timestamp resolution.
        Files.setLastModifiedTime(path, FileTime.fromMillis(before.toMillis() + 5000));
    }

    private long albumId(long trackId) {
        return jdbc.queryForObject("SELECT album_id FROM track WHERE track_id = ?", Long.class, trackId);
    }

    /**
     * @param path exact file path in the catalogue
     * @return the ID used to check playlist membership across scans
     */
    private long id(Path path) {
        return jdbc.queryForObject("SELECT track_id FROM track WHERE location = ?", Long.class, path.toString());
    }

    /**
     * Runs a scan and checks the number of files selected for extraction, including failed reads.
     *
     * @param expectedReads expected number of tag reads, independent of the total inventory size
     */
    private void scan(int expectedReads) {
        service.scanLibrary();
        cleanJpa();
        assertNull(scanStatus.getLibraryScanStatus());
        assertEquals(expectedReads, jdbc.queryForObject("""
                SELECT total_track_scanned FROM scan_status WHERE NOT is_active AND scan_step_id = ?
                ORDER BY scan_status_id DESC LIMIT 1
                """, Integer.class, ScanStepEnum.DONE.getStepId()));
    }

    /**
     * Creates a playlist with one row per occurrence, including repeated tracks.
     *
     * @param playlistId ID of the new playlist
     * @param tracks     track IDs in playback order
     */
    private void playlist(long playlistId, long... tracks) {
        jdbc.update("""
                INSERT INTO playlist (playlist_id, name, creation_date, is_public, is_public_editable, append_track)
                VALUES (?, 'test', now(), false, false, false)
                """, playlistId);
        for (int i = 0; i < tracks.length; i++) {
            jdbc.update("""
                    INSERT INTO playlist_track (playlist_track_id, playlist_id, track_id, rank, date_added)
                    VALUES (nextval('seq_playlist_track'), ?, ?, ?, now())
                    """, playlistId, tracks[i], i + 1);
        }
    }

    /**
     * @param playlistId playlist to inspect
     * @return the remaining track IDs in playback order
     */
    private List<Long> contents(long playlistId) {
        return jdbc.queryForList("SELECT track_id FROM playlist_track WHERE playlist_id = ? ORDER BY rank",
                Long.class, playlistId);
    }

    @Test
    void inventoryIncludesEveryAlbumAndSkipsStFolder() throws IOException {
        LibraryConstant.LIBRARY_PATH = fixtures;
        // Check every artist, album and track count independently of directory traversal order.
        LibraryScanResultDto inventory = manager.scanLibraryFolder();
        assertEquals(2, inventory.getArtists().size());
        assertEquals(8, inventory.getTotalScannedTracks());
        assertEquals(4, inventory.getCoverPaths().size());
        inventory.getArtists().forEach(artist -> {
            assertEquals(2, artist.getAlbums().size());
            artist.getAlbums().forEach(album -> assertEquals(2, album.getTracks().size()));
        });
        LibraryConstant.LIBRARY_PATH = root;
        copy(".stfolder/hidden/1.mp3");
        assertEquals(0, manager.scanLibraryFolder().getTotalScannedTracks());
    }

    @Test
    void onlyTracksWithTagTotalsAreImportedAndRejectedFilesAreRetried() {
        LibraryConstant.LIBRARY_PATH = fixtures;
        scan(8);
        // Albums 2 and 4 have no track total tags.
        assertEquals(4, jdbc.queryForObject("SELECT count(*) FROM track", Integer.class));
        assertEquals(List.of(5, 3), jdbc.queryForList("SELECT total_track FROM album ORDER BY title", Integer.class));
        assertEquals(List.of(2, 4), jdbc.queryForList("SELECT disk_total FROM album ORDER BY title", Integer.class));
        scan(4);
    }

    @Test
    void unchangedFilesStillAllowEmptyAlbumCleanupAndEvictOnlyOnChange() throws IOException {
        copy("Artist/Album/1.mp3");
        scan(1);
        Cache artists = CacheEnum.getCache(CacheEnum.ALL_ARTISTS_VIEW, cacheManager);
        artists.put("artists", new ArtistMinimalInfoDto("Artist", false));
        scan(0);
        assertNotNull(artists.get("artists"));

        jdbc.update("""
                INSERT INTO album (album_id, title, total_track, release_year, release_date, duration, disk_total)
                VALUES (-1, 'Empty', 0, 2020, CURRENT_DATE, 0, 0)
                """);
        scan(0);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM album WHERE album_id = -1", Integer.class));
        assertNull(artists.get("artists"));
    }

    @Test
    void cleanupRemovesUnusedEntriesEvenWhenOnlyDerivedReferencesRemain() throws IOException {
        copy("Artist/Album/1.mp3");
        scan(1);
        jdbc.update("INSERT INTO artist (artist_id, name, is_label, last_modification_date) VALUES (-1, 'Unused', false, now())");
        jdbc.update("INSERT INTO genre (genre_id, name) VALUES (-1, 'Unused')");
        jdbc.update("INSERT INTO label (label_id, name, artist_released) VALUES (-1, 'Unused', false)");
        jdbc.update("INSERT INTO recording_location (recording_location_id, label) VALUES (-1, 'Unused')");
        jdbc.update("INSERT INTO random_release_artist VALUES (-1, -1, -1)");
        jdbc.update("INSERT INTO random_genre VALUES (-1, -1, -1)");
        jdbc.update("INSERT INTO random_label VALUES (-1, -1, -1)");
        jdbc.update("""
                INSERT INTO thumbnail_error (thumb_err_id, error, processed, artist_id, genre_id, label_id)
                VALUES (-1, 'missing', false, -1, NULL, NULL), (-2, 'missing', false, NULL, -1, NULL),
                       (-3, 'missing', false, NULL, NULL, -1)
                """);

        scan(0);
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM artist WHERE artist_id = -1", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM genre WHERE genre_id = -1", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM label WHERE label_id = -1", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM recording_location WHERE recording_location_id = -1", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM thumbnail_error WHERE thumb_err_id < 0", Integer.class));
        scan(0);
        verify(thumbnails, times(2)).launchThumbnailGenerationDuringScan();
    }

    @Test
    void cleanupPreservesEachCreditAndIndependentArtistLinks() throws IOException {
        Path track = copy("Artist/Album/1.mp3");
        scan(1);
        jdbc.update("""
                INSERT INTO artist (artist_id, name, is_label, last_modification_date, location)
                SELECT -n, concat('Artist ', n), false, now(), concat('/old/', n) FROM generate_series(1, 11) n
                """);
        jdbc.update("INSERT INTO band_member VALUES (-1, -1, -2)");
        jdbc.update("INSERT INTO bio (bio_id, text) VALUES (-1, 'notes')");
        jdbc.update("UPDATE artist SET bio_id = -1 WHERE artist_id = -3");
        jdbc.update("INSERT INTO label (label_id, name, artist_released) VALUES (-1, 'Independent', false)");
        jdbc.update("UPDATE artist SET label_id = -1 WHERE artist_id = -4");
        long trackId = id(track);
        jdbc.update("INSERT INTO track_band_artist VALUES (?, -5)", trackId);
        jdbc.update("INSERT INTO track_performer VALUES (?, -6)", trackId);
        jdbc.update("INSERT INTO track_composer VALUES (?, -7)", trackId);
        jdbc.update("INSERT INTO track_arranger VALUES (?, -8)", trackId);
        jdbc.update("INSERT INTO track_engineer VALUES (?, -9)", trackId);
        jdbc.update("INSERT INTO track_producer VALUES (?, -10)", trackId);
        jdbc.update("INSERT INTO track_lyricist VALUES (?, -11)", trackId);
        jdbc.update("INSERT INTO recording_location (recording_location_id, label) VALUES (-1, 'Studio')");
        jdbc.update("INSERT INTO album_recording_location SELECT album_id, -1 FROM album");

        scan(0);
        assertEquals(11, jdbc.queryForObject("SELECT count(*) FROM artist WHERE artist_id < 0 AND location IS NULL", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM recording_location WHERE recording_location_id = -1", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM label WHERE label_id = -1", Integer.class));

        // Reimporting the original tags removes the seven temporary credits.
        Files.setLastModifiedTime(track, FileTime.fromMillis(Files.getLastModifiedTime(track).toMillis() + 5000));
        scan(1);
        assertEquals(List.of(-4L, -3L, -2L, -1L),
                jdbc.queryForList("SELECT artist_id FROM artist WHERE artist_id < 0 ORDER BY artist_id", Long.class));
    }

    @Test
    void samePathsAreStableAcrossScansEvenWithOverlappingArtistNames() throws IOException {
        // Prefix and wildcard queries would confuse these distinct artist paths.
        Path first = copy("Air/A/1.MP3");
        Path second = copy("Airbag/B/2.flac");
        copy("A%_r/C/3.mp3");
        scan(3);
        long oldId = id(first);
        playlist(1, oldId, id(second));
        scan(0);
        verify(thumbnails, times(1)).launchThumbnailGenerationDuringScan();
        assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM track", Integer.class));
        assertEquals(List.of(oldId, id(second)), contents(1));
    }

    @Test
    void olderTimestampAndLegacyTrackAreReimportedWithoutReplacingPlaylistEntries() throws IOException {
        Path first = copy("Artist/Album/1.mp3");
        Path second = copy("Artist/Album/2.mp3");
        scan(2);
        long oldId = id(first);
        playlist(1, oldId);
        // Give the unchanged track a distinct duration so a partial album sum is detectable.
        jdbc.update("UPDATE track SET duration = 123 WHERE track_id = ?", id(second));
        Files.setLastModifiedTime(first, FileTime.fromMillis(1000));
        scan(1);
        assertEquals(oldId, id(first));
        assertEquals(List.of(oldId), contents(1));
        assertEquals(jdbc.queryForObject("SELECT sum(duration) FROM track", Double.class),
                jdbc.queryForObject("SELECT duration FROM album", Double.class));
        // Simulate the first scan of a track imported before file attributes were recorded.
        jdbc.update("UPDATE track SET file_modified_ns = NULL, file_size = NULL WHERE track_id = ?", oldId);
        scan(1);
        scan(0);
        assertEquals(oldId, id(first));
    }

    @Test
    void emptyFirstScanAcceptsTracksOnTheNextScan() throws IOException {
        scan(0);
        verifyNoInteractions(thumbnails);
        Path first = copy("Artist/Album/1.mp3");
        scan(1);
        assertTrue(id(first) > 0);
    }

    @Test
    void addingOneTrackReusesTheAlbumAndKeepsExistingCredits() throws IOException {
        Path first = copy("Artist/Album/5.flac");
        scan(1);
        long track = id(first);
        long album = albumId(track);
        String credits = "SELECT artist_id FROM track_band_artist WHERE track_id = ? ORDER BY artist_id";
        List<Long> artists = jdbc.queryForList(credits, Long.class, track);
        assertFalse(artists.isEmpty());

        Path second = Files.copy(fixtures.resolve("artist2/alb3/6.flac"), first.resolveSibling("6.flac"));
        scan(1);
        assertEquals(track, id(first));
        assertEquals(album, albumId(track));
        assertEquals(album, albumId(id(second)));
        assertEquals(artists, jdbc.queryForList(credits, Long.class, track));
        assertEquals(List.of("5", "6"), jdbc.queryForList("SELECT title FROM track ORDER BY title", String.class));
        scan(0);
    }

    @Test
    void mixedRescanReconcilesOneAlbumAndPreservesUnchangedTracks() throws Exception {
        Path kept = copy("Artist/Album/1.flac");
        Path edited = copy("Artist/Album/2.flac");
        Path removed = copy("Artist/Album/3.flac");
        scan(3);
        long keptId = id(kept);
        long editedId = id(edited);
        long removedId = id(removed);
        long album = albumId(keptId);
        playlist(1, removedId, editedId, keptId, removedId, editedId);

        Files.delete(removed);
        editTags(edited, Map.of(FieldKey.TITLE, "Revised"));
        Path added = copy("Artist/Album/4.flac");
        scan(2);

        assertEquals(keptId, id(kept));
        assertEquals(editedId, id(edited));
        assertEquals("Revised", jdbc.queryForObject("SELECT title FROM track WHERE track_id = ?", String.class, editedId));
        assertNotEquals(removedId, id(added));
        assertEquals(List.of(editedId, keptId, editedId), contents(1));
        assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM track", Integer.class));
        assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM track WHERE album_id = ?", Integer.class, album));
        assertEquals(jdbc.queryForObject("SELECT sum(duration) FROM track", Double.class),
                jdbc.queryForObject("SELECT duration FROM album WHERE album_id = ?", Double.class, album));
        scan(0);
    }

    @Test
    void editedTagsReplaceMetadataAndCreditsWithoutReplacingTrackOrAlbum() throws Exception {
        Path file = copy("Artist/Album/1.flac");
        scan(1);
        long track = id(file);
        long album = albumId(track);
        playlist(1, track, track);

        editTags(file, Map.of(FieldKey.TITLE, "New title", FieldKey.ALBUM, "New album",
                FieldKey.ALBUM_ARTIST, "New band", FieldKey.ARTIST, "New artist",
                FieldKey.COMPOSER, "New composer", FieldKey.GENRE, "New genre"));
        scan(1);

        assertEquals(track, id(file));
        assertEquals(album, albumId(track));
        assertEquals(List.of(track, track), contents(1));
        assertEquals("New title", jdbc.queryForObject("SELECT title FROM track WHERE track_id = ?", String.class, track));
        assertEquals("New album", jdbc.queryForObject("SELECT title FROM album WHERE album_id = ?", String.class, album));
        assertEquals("New band", jdbc.queryForObject("""
                SELECT name FROM album JOIN artist USING (artist_id) WHERE album_id = ?
                """, String.class, album));
        assertEquals(List.of("New artist"), jdbc.queryForList("""
                SELECT name FROM track_band_artist JOIN artist USING (artist_id) WHERE track_id = ?
                """, String.class, track));
        assertEquals(List.of("New composer"), jdbc.queryForList("""
                SELECT name FROM track_composer JOIN artist USING (artist_id) WHERE track_id = ?
                """, String.class, track));
        assertEquals(List.of("New genre"), jdbc.queryForList("""
                SELECT name FROM track_genre JOIN genre USING (genre_id) WHERE track_id = ?
                """, String.class, track));
        assertEquals(List.of("New genre"), jdbc.queryForList("""
                SELECT name FROM random_genre JOIN genre USING (genre_id)
                """, String.class));
        assertEquals(List.of("New band"), jdbc.queryForList("""
                SELECT name FROM random_release_artist JOIN artist USING (artist_id)
                """, String.class));
        scan(0);
    }

    @Test
    void invalidTagEditKeepsPreviousMetadataUntilCorrected() throws Exception {
        Path file = copy("Artist/Album/1.flac");
        scan(1);
        long track = id(file);
        playlist(1, track);
        String title = "SELECT title FROM track WHERE track_id = ?";
        String previous = jdbc.queryForObject(title, String.class, track);

        editTags(file, Map.of(FieldKey.TITLE, "Corrected", FieldKey.TRACK_TOTAL, "0"));
        scan(1);
        assertEquals(previous, jdbc.queryForObject(title, String.class, track));
        assertEquals(List.of(track), contents(1));
        scan(1);

        editTags(file, Map.of(FieldKey.TRACK_TOTAL, "3"));
        scan(1);
        assertEquals(track, id(file));
        assertEquals("Corrected", jdbc.queryForObject(title, String.class, track));
        assertEquals(List.of(track), contents(1));
        scan(0);
    }

    @Test
    void addingAndRemovingAnAlbumPreservesTheExistingArtistAndAlbum() throws Exception {
        Path original = copy("Artist/First/1.flac");
        scan(1);
        long track = id(original);
        long album = albumId(track);
        long artist = jdbc.queryForObject("SELECT artist_id FROM album", Long.class);

        Path extra = copy("Artist/Second/2.flac");
        editTags(extra, Map.of(FieldKey.ALBUM, "Second"));
        scan(1);
        assertNotEquals(album, albumId(id(extra)));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM album WHERE artist_id = ?", Integer.class, artist));

        Files.delete(extra);
        Files.delete(extra.getParent());
        scan(0);
        assertEquals(track, id(original));
        assertEquals(album, albumId(track));
        assertEquals(artist, jdbc.queryForObject("SELECT artist_id FROM album", Long.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM track", Integer.class));
    }

    @ParameterizedTest
    @CsvSource({"Artist, artist 2", "Other, Another band"})
    void movingToAnExistingAlbumCreatesANewTrack(String folder, String albumArtist) throws Exception {
        Path source = copy("Artist/First/1.flac");
        Path original = copy(folder + "/Second/2.flac");
        Map<FieldKey, String> destinationTags = Map.of(FieldKey.ALBUM, "Second", FieldKey.ALBUM_ARTIST, albumArtist);
        editTags(original, destinationTags);
        scan(2);
        long oldId = id(source);
        long keptId = id(original);
        long destination = albumId(keptId);
        playlist(1, oldId, keptId, oldId);

        Path moved = Files.move(source, original.resolveSibling("1.flac"));
        editTags(moved, destinationTags);
        scan(1);
        assertNotEquals(oldId, id(moved));
        assertEquals(keptId, id(original));
        assertEquals(destination, albumId(id(moved)));
        assertEquals(List.of(keptId), contents(1));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM album", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM track", Integer.class));
        scan(0);
    }

    @Test
    void missingArtistRemovesAllOccurrencesAndPreservesOrder() throws IOException {
        Path first = copy("Air/A/1.mp3");
        Path second = copy("Air/A/2.mp3");
        Path gone = copy("Airbag/B/3.flac");
        scan(3);
        long removed = id(gone);
        playlist(1, removed, id(second), removed, id(first));
        playlist(2, id(first), removed);
        jdbc.update("INSERT INTO moodbar_error VALUES (1, 'test', ?)", removed);
        jdbc.update("INSERT INTO bio (bio_id, text) VALUES (-1, 'album notes')");
        jdbc.update("INSERT INTO recording_location (recording_location_id, label) VALUES (-1, 'studio')");
        jdbc.update("INSERT INTO album_bio SELECT album_id, -1 FROM track WHERE track_id = ?", removed);
        jdbc.update("INSERT INTO album_recording_location SELECT album_id, -1 FROM track WHERE track_id = ?", removed);
        Files.delete(gone);
        Files.delete(gone.getParent());
        Files.delete(gone.getParent().getParent());
        scan(0);
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM track", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM recording_location WHERE recording_location_id = -1", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM album", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM artist WHERE location IS NOT NULL", Integer.class));
        assertEquals(List.of(id(second), id(first)), contents(1));
        assertEquals(List.of(id(first)), contents(2));
        assertEquals(List.of(1, 2), jdbc.queryForList("SELECT rank FROM playlist_track WHERE playlist_id=1 ORDER BY rank", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM moodbar_error WHERE track_id = ?", Integer.class, removed));
    }

    @Test
    void renameCreatesAnotherTrackAndRemovesTheOldPlaylistEntry() throws IOException {
        Path old = copy("Artist/Album/1.mp3");
        scan(1);
        long oldId = id(old);
        playlist(1, oldId);
        Path renamed = Files.move(old, old.resolveSibling("new.mp3"));
        scan(1);
        assertNotEquals(oldId, id(renamed));
        assertTrue(contents(1).isEmpty());
    }

    @Test
    void emptyMountFailsWithoutClearingLibraryOrPlaylist() throws IOException {
        Path track = copy("Artist/Album/1.mp3");
        scan(1);
        long oldId = id(track);
        playlist(1, oldId);
        Files.delete(track);
        MzkRuntimeException error = assertThrows(MzkRuntimeException.class, service::scanLibrary);
        assertTrue(error.getMessage().contains("database contains tracks but no audio files were found on disk"));
        cleanJpa();
        assertEquals(oldId, id(track));
        assertEquals(List.of(oldId), contents(1));
        assertEquals("reference.scan_status.failed", scanStatus.getLibraryScanStatus().statusCode());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM scan_status WHERE NOT is_active AND scan_step_id = ?",
                Integer.class, ScanStepEnum.FAILED.getStepId()));
    }

    @Test
    void unreadableTrackIsRetriedAndDoesNotBlockOtherArtists() throws IOException {
        Path file = copy("Artist/Album/1.mp3");
        scan(1);
        long oldId = id(file);
        playlist(1, oldId);
        FileTime time = Files.getLastModifiedTime(file);
        Files.writeString(file, "broken");
        // Keep the timestamp unchanged to exercise size-based change detection.
        Files.setLastModifiedTime(file, time);
        Path other = copy("Other/Album/2.flac");
        scan(2);
        assertEquals(oldId, id(file));
        assertTrue(id(other) > 0);
        assertEquals(List.of(oldId), contents(1));
        scan(1);
        Files.delete(file);
        copy("Artist/Album/1.mp3");
        Files.setLastModifiedTime(file, FileTime.fromMillis(time.toMillis() - 2000));
        scan(1);
        assertEquals(oldId, id(file));
        scan(0);
    }

    @Test
    void deletionAloneUpdatesAlbumDurationWithoutRereadingTheRemainingFile() throws IOException {
        Path kept = copy("Artist/Album/1.mp3");
        Path gone = copy("Artist/Album/2.mp3");
        scan(2);
        jdbc.update("UPDATE track SET duration = 64 WHERE track_id = ?", id(kept));
        Files.delete(gone);
        scan(0);
        assertEquals(5, jdbc.queryForObject("SELECT total_track FROM album", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT disk_total FROM album", Integer.class));
        assertEquals(64.0, jdbc.queryForObject("SELECT duration FROM album", Double.class));
    }

    @Test
    void missingRootAndInvalidHierarchyDoNotStartReconciliation() throws IOException {
        Path track = copy("Artist/Album/1.mp3");
        scan(1);
        long oldId = id(track);
        LibraryConstant.LIBRARY_PATH = root.resolve("offline");
        assertThrows(MzkRuntimeException.class, service::scanLibrary);
        LibraryConstant.LIBRARY_PATH = root;
        copy("stray.mp3");
        assertThrows(MzkRuntimeException.class, service::scanLibrary);
        assertEquals(oldId, id(track));
        Files.delete(root.resolve("stray.mp3"));
        scan(0);
    }

    @Test
    void allExtractionBatchesAreIntegratedIncludingTheLastPartialBatch() throws IOException {
        // With 40 folders per batch, the final folder must still be submitted for extraction.
        for (int i = 0; i < 41; ++i) {
            copy("Artist" + i + "/Album/track.mp3");
        }
        scan(41);
        assertEquals(41, jdbc.queryForObject("SELECT count(*) FROM track", Integer.class));
        scan(0);
    }

    @Test
    void largeDeletionCleansTrackAssociationsAcrossBatches() throws IOException {
        Path kept = copy("Kept/Album/1.mp3");
        scan(1);
        // Seed one more missing track than fits in a single batch of 1,000 association deletions.
        long keptId = id(kept);
        jdbc.update("""
                INSERT INTO track (track_id, title, disc_number, track_number, duration, location, is_mp3)
                SELECT -n, 'gone', 1, n, 30, concat(?, '/Lost/Album/', n, '.mp3'), true
                FROM generate_series(1, 1001) n
                """, root.toString());
        jdbc.update("""
                INSERT INTO track_genre (track_id, genre_id)
                SELECT -n, (SELECT min(genre_id) FROM genre) FROM generate_series(1, 1001) n
                """);
        playlist(1, -1, keptId, -1001);
        scan(0);
        assertEquals(List.of(keptId), contents(1));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM track", Integer.class));
    }

    @Test
    void failedReconciliationRollsBackAlreadyIntegratedFiles() throws IOException {
        Path added = copy("New/Album/1.mp3");
        LibraryScanResultDto inventory = manager.scanLibraryFolder();
        // This track is back on disk by the time the final deletion check runs.
        Path back = copy("Old/Album/2.mp3");
        jdbc.update("""
                INSERT INTO track (track_id, title, disc_number, track_number, duration, location, is_mp3)
                VALUES (-1, 'old', 1, 1, 30, ?, true)
                """, back.toString());
        status.startScan();
        assertThrows(MzkRuntimeException.class, () -> synchronizationService.synchronizeLibrary(inventory));
        assertTrue(id(added) > 0);
        // End the outer test transaction and check that the batch did not commit independently.
        TestTransaction.end();
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM track WHERE location = ?", Integer.class, added.toString()));
    }

    @Test
    void incompleteDirectoryListingStopsTraversal() {
        IOException failure = new IOException("lost connection");
        assertSame(failure, assertThrows(IOException.class,
                () -> new AudioFileVisitor().postVisitDirectory(root, failure)));
    }

    @Test
    void anotherScanCannotFinishTheActiveScan() {
        status.startScan();
        assertThrows(MzkRuntimeException.class, service::scanLibrary);
        assertThrows(MzkRuntimeException.class, status::checkNoActiveScan);
        status.endLibraryScan(ScanStepEnum.DONE);
    }
}
