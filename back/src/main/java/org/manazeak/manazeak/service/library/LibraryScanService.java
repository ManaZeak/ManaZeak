package org.manazeak.manazeak.service.library;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.manazeak.manazeak.constant.library.ScanStepEnum;
import org.manazeak.manazeak.entity.dto.library.scan.LibraryScanResultDto;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.manazeak.manazeak.manager.library.LibraryScanManager;
import org.manazeak.manazeak.manager.library.status.LibraryScanStatusManager;
import org.manazeak.manazeak.manager.library.thumbnail.ThumbnailManager;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;

/**
 * Coordinates the asynchronous library scan.
 * The first run imports the library. Later runs reuse the same process to update it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LibraryScanService {

    private final LibraryScanManager libraryScanManager;
    private final LibrarySynchronizationService synchronizationService;
    private final ThumbnailManager thumbnailManager;
    private final LibraryScanStatusManager libraryScanStatusManager;

    /**
     * Collects the complete file inventory before starting the database transaction.
     * The scan stays active through thumbnail generation so another scan cannot start
     * while the workers are still reading the newly committed catalogue.
     *
     * @throws MzkRuntimeException if a scan is already active or the inventory cannot be completed
     */
    @Async
    public void scanLibrary() {
        // Start outside the try block so a rejected request cannot end another scan in finally.
        libraryScanStatusManager.startScan();
        ScanStepEnum outcome = ScanStepEnum.FAILED;
        try {
            // A failed directory walk must never supply a partial list of tracks for deletion.
            libraryScanStatusManager.setCurrentStep(ScanStepEnum.ENUMERATING_FILES);
            LibraryScanResultDto inventory = libraryScanManager.scanLibraryFolder();
            // The thumbnail workers use other connections and must see committed tracks.
            if (synchronizationService.synchronizeLibrary(inventory)) {
                thumbnailManager.launchThumbnailGenerationDuringScan();
            }
            outcome = ScanStepEnum.DONE;
        } catch (IOException e) {
            throw new MzkRuntimeException("Incomplete library scan", e);
        } finally {
            // Record the outcome separately so a rollback still leaves a visible failure.
            libraryScanStatusManager.endLibraryScan(outcome);
        }
        log.info("Library scan completed.");
    }
}
