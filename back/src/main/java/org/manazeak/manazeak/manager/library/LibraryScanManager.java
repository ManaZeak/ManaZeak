package org.manazeak.manazeak.manager.library;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.manazeak.manazeak.constant.library.LibraryConstant;
import org.manazeak.manazeak.constant.library.ScanStepEnum;
import org.manazeak.manazeak.daos.library.integration.LibraryCleanupDAO;
import org.manazeak.manazeak.daos.library.integration.track.TrackIntegrationDAO;
import org.manazeak.manazeak.entity.dto.library.scan.IndexedTrack;
import org.manazeak.manazeak.entity.dto.library.scan.LibraryScanResultDto;
import org.manazeak.manazeak.entity.dto.library.scan.ScannedAlbumDto;
import org.manazeak.manazeak.entity.dto.library.scan.ScannedArtistDto;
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

/**
 * Builds a file inventory and reconciles it with the catalogue by exact track path.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LibraryScanManager {

    private final TrackIntegrationDAO trackDAO;
    private final LibraryCleanupDAO cleanupDAO;
    private final LibraryIntegrationManager integrationManager;
    private final LibraryScanStatusManager statusManager;
    private final RandomInitializationManager randomManager;

    /**
     * Walks the library once, grouping audio files by artist and album before reading any tags.
     *
     * @return the discovered artists, cover paths and total number of audio files
     * @throws IOException if the root is unavailable or any directory cannot be fully listed
     * @throws MzkRuntimeException if the folder hierarchy is invalid
     */
    public LibraryScanResultDto scanLibraryFolder() throws IOException {
        // Match the absolute paths recorded by the tag reader.
        Path root = LibraryConstant.LIBRARY_PATH.toAbsolutePath().normalize();
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Library directory unavailable: " + root);
        }
        // The visitor collects file attributes during the walk for the later change comparison.
        AudioFileVisitor visitor = new AudioFileVisitor();
        Files.walkFileTree(root, visitor);
        return new LibraryScanResultDto(visitor.getArtists(), visitor.getCoverPaths(), visitor.getTotalScannedTrack());
    }

    /**
     * Applies additions, updates and confirmed deletions in one transaction. A file seen
     * during the walk keeps its track ID and playlist entries even if tag extraction fails.
     *
     * @param inventory complete result of {@link #scanLibraryFolder()}, filtered in place
     * @return {@code true} if catalogue changes require refreshing derived views
     * @throws MzkRuntimeException if an empty inventory would clear a populated library,
     *                            a deletion cannot be confirmed or extraction is interrupted
     */
    @CacheEvict(value = {"all_artists_view", "detail_genre_view"}, allEntries = true, condition = "#result")
    public boolean synchronizeLibrary(LibraryScanResultDto inventory) {
        // Start with every stored path so even a missing artist directory is accounted for.
        Map<String, IndexedTrack> missing = trackDAO.loadTrackIndex();
        // A disconnected mount can still present a readable, empty directory.
        if (inventory.getTotalScannedTracks() == 0 && !missing.isEmpty()) {
            throw new MzkRuntimeException("The database contains tracks but no audio files were found on disk. Check the library mount before scanning again.");
        }

        // Progress counts files selected for tag extraction, including retries.
        int changed = retainChanges(inventory, missing);
        statusManager.setNumberTrackScanned(changed);
        log.info("Found {} tracks, {} new or modified and {} missing", inventory.getTotalScannedTracks(), changed, missing.size());
        if (changed > 0 || !missing.isEmpty()) {
            statusManager.setCurrentStep(ScanStepEnum.INTEGRATION);
        }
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
        boolean cleaned = cleanupDAO.removeUnusedEntries();
        if (changed == 0 && missing.isEmpty() && !cleaned) {
            return false;
        }
        // Rebuild random selections only after additions and deletions have both been applied.
        randomManager.initRandomTables();
        return true;
    }

    /**
     * Removes unchanged tracks from the extraction queue and all observed paths from
     * the database index. The inventory's original file count stays available for reporting.
     *
     * @param inventory artist and album lists to narrow to files requiring tag extraction
     * @param missing   mutable index of stored paths, containing only deletion candidates on return
     * @return the number of new or modified files left in the inventory
     */
    private static int retainChanges(LibraryScanResultDto inventory, Map<String, IndexedTrack> missing) {
        int changed = 0;
        for (ScannedArtistDto artist : inventory.getArtists()) {
            for (ScannedAlbumDto album : artist.getAlbums()) {
                album.getTracks().removeIf(file -> {
                    // An exact lookup keeps similarly named folders such as Air and Airbag independent.
                    IndexedTrack indexed = missing.remove(file.getFileInfo().location());
                    if (indexed == null) {
                        return false;
                    }
                    // Carry the existing ID through extraction so edits preserve playlist membership.
                    if (indexed.matches(file.getFileInfo())) {
                        return true;
                    }
                    file.setFileInfo(file.getFileInfo().withTrackId(indexed.id()));
                    return false;
                });
                changed += album.getTracks().size();
            }
            // Skip empty folders when scheduling extraction, including those with only unchanged tracks.
            artist.getAlbums().removeIf(album -> album.getTracks().isEmpty());
        }
        inventory.getArtists().removeIf(artist -> artist.getAlbums().isEmpty());
        return changed;
    }
}
