package org.manazeak.manazeak.manager.library;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.manazeak.manazeak.annotations.TransactionalWithRollback;
import org.manazeak.manazeak.constant.library.LibraryConstant;
import org.manazeak.manazeak.constant.library.ScanStepEnum;
import org.manazeak.manazeak.daos.library.integration.track.TrackIntegrationDAO;
import org.manazeak.manazeak.entity.dto.library.scan.IndexedTrack;
import org.manazeak.manazeak.entity.dto.library.scan.LibraryScanResultDto;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.manazeak.manazeak.manager.library.integration.LibraryIntegrationManager;
import org.manazeak.manazeak.manager.library.integration.random.RandomInitializationManager;
import org.manazeak.manazeak.manager.library.status.LibraryScanStatusManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class LibraryScanManager {

    private final TrackIntegrationDAO trackDAO;
    private final LibraryIntegrationManager integrationManager;
    private final LibraryScanStatusManager statusManager;
    private final RandomInitializationManager randomManager;

    public LibraryScanResultDto scanLibraryFolder() throws IOException {
        Path root = LibraryConstant.LIBRARY_PATH.toAbsolutePath().normalize();
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Library directory unavailable: " + root);
        }
        AudioFileVisitor visitor = new AudioFileVisitor();
        Files.walkFileTree(root, visitor);
        return new LibraryScanResultDto(visitor.getArtists(), visitor.getCoverPaths(), visitor.getTotalScannedTrack());
    }

    /**
     * Reconcile a complete inventory in one transaction. Consume every observed path before
     * parsing tags, so an unreadable file can never become a deletion candidate.
     */
    @TransactionalWithRollback
    @CacheEvict(value = {"all_artists_view", "detail_genre_view"}, allEntries = true, condition = "#result")
    public boolean synchronizeLibrary(LibraryScanResultDto inventory) {
        Map<String, IndexedTrack> missing = trackDAO.loadTrackIndex();
        if (inventory.getTotalScannedTracks() == 0 && !missing.isEmpty()) {
            throw new MzkRuntimeException("No audio files found. Check the library mount before scanning again.");
        }

        int changed = retainChanges(inventory, missing);
        statusManager.setNumberTrackScanned(changed);
        log.info("Found {} tracks, {} new or modified and {} missing", inventory.getTotalScannedTracks(), changed, missing.size());
        if (changed == 0 && missing.isEmpty()) {
            return false;
        }

        statusManager.setCurrentStep(ScanStepEnum.INTEGRATION);
        if (changed > 0) {
            integrationManager.integrateScannedLibrary(inventory.getArtists());
        }
        if (!missing.isEmpty()) {
            // Recheck candidates after extraction. An inaccessible or reappearing file is not a deletion.
            Path root = LibraryConstant.LIBRARY_PATH.toAbsolutePath().normalize();
            for (String location : missing.keySet()) {
                Path path = Path.of(location).normalize();
                if (!path.startsWith(root) || !Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) {
                    throw new MzkRuntimeException("Cannot confirm missing track: " + location);
                }
            }
            trackDAO.removeMissingTracks(missing.values().stream().map(IndexedTrack::id).toList());
        }
        randomManager.initRandomTables();
        return true;
    }

    private int retainChanges(LibraryScanResultDto inventory, Map<String, IndexedTrack> missing) {
        int changed = 0;
        for (var artist : inventory.getArtists()) {
            for (var album : artist.getAlbums()) {
                album.getTracks().removeIf(file -> {
                    IndexedTrack indexed = missing.remove(file.getTrackPath().toString());
                    if (indexed == null) {
                        return false;
                    }
                    file.setTrackId(indexed.id());
                    return indexed.matches(file);
                });
                changed += album.getTracks().size();
            }
            artist.getAlbums().removeIf(album -> album.getTracks().isEmpty());
        }
        inventory.getArtists().removeIf(artist -> artist.getAlbums().isEmpty());
        return changed;
    }
}
