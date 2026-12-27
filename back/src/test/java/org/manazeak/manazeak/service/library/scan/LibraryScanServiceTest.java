package org.manazeak.manazeak.service.library.scan;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.manazeak.manazeak.AbstractManaZeakTest;
import org.manazeak.manazeak.constant.library.LibraryConstant;
import org.manazeak.manazeak.constant.library.ScanStepEnum;
import org.manazeak.manazeak.entity.dto.library.scan.LibraryScanResultDto;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.manazeak.manazeak.manager.library.AudioFileVisitor;
import org.manazeak.manazeak.manager.library.LibraryScanManager;
import org.manazeak.manazeak.manager.library.status.LibraryScanStatusManager;
import org.manazeak.manazeak.manager.library.thumbnail.ThumbnailManager;
import org.manazeak.manazeak.service.library.LibraryScanService;
import org.manazeak.manazeak.service.library.LibraryScanStatusService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Exercises file discovery, tag extraction and database reconciliation across successive scans.
 * Tests that change the library work on temporary copies of the audio fixtures.
 */
class LibraryScanServiceTest extends AbstractManaZeakTest {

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
        service = new LibraryScanService(manager, thumbnails, status);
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
    void inventoryIncludesEveryAlbumAndSkipsSyncthing() throws IOException {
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
    void firstScanImportsAllFixtureTracksAndTheSecondReadsNone() {
        LibraryConstant.LIBRARY_PATH = fixtures;
        scan(8);
        assertEquals(8, jdbc.queryForObject("SELECT count(*) FROM track", Integer.class));
        // Albums 1 and 3 supply track totals in their tags. Albums 2 and 4 rely on the files present.
        assertEquals(List.of(5, 2, 3, 2), jdbc.queryForList("SELECT total_track FROM album ORDER BY title", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT disk_total FROM album WHERE title = 'Album 4'", Integer.class));
        scan(0);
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
    void missingArtistRemovesAllOccurrencesAndPreservesOrder() throws IOException {
        Path first = copy("Air/A/1.mp3");
        Path second = copy("Air/A/2.mp3");
        Path gone = copy("Airbag/B/3.flac");
        scan(3);
        long removed = id(gone);
        playlist(1, removed, id(second), removed, id(first));
        playlist(2, id(first), removed);
        jdbc.update("INSERT INTO moodbar_error VALUES (1, 'test', ?)", removed);
        Files.delete(gone);
        Files.delete(gone.getParent());
        Files.delete(gone.getParent().getParent());
        scan(0);
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM track", Integer.class));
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
        assertThrows(MzkRuntimeException.class, service::scanLibrary);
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
        status.startScan(true);
        assertThrows(MzkRuntimeException.class, () -> manager.synchronizeLibrary(inventory));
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
        status.startScan(true);
        assertThrows(MzkRuntimeException.class, service::scanLibrary);
        assertThrows(MzkRuntimeException.class, status::checkNoActiveScan);
        status.endLibraryScan(ScanStepEnum.DONE);
    }
}
