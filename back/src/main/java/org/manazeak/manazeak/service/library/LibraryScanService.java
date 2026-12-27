package org.manazeak.manazeak.service.library;

import lombok.RequiredArgsConstructor;
import org.manazeak.manazeak.constant.library.ScanStepEnum;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.manazeak.manazeak.manager.library.LibraryScanManager;
import org.manazeak.manazeak.manager.library.status.LibraryScanStatusManager;
import org.manazeak.manazeak.manager.library.thumbnail.ThumbnailManager;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
@RequiredArgsConstructor
public class LibraryScanService {

    private final LibraryScanManager libraryScanManager;
    private final ThumbnailManager thumbnailManager;
    private final LibraryScanStatusManager libraryScanStatusManager;

    @Async
    public void scanLibrary() {
        // Only the owner of the active scan may finish it.
        libraryScanStatusManager.startScan(true);
        ScanStepEnum outcome = ScanStepEnum.FAILED;
        try {
            libraryScanStatusManager.setCurrentStep(ScanStepEnum.ENUMERATING_FILES);
            var inventory = libraryScanManager.scanLibraryFolder();
            // The thumbnail workers use other connections and must see committed tracks.
            if (libraryScanManager.synchronizeLibrary(inventory)) {
                thumbnailManager.launchThumbnailGenerationDuringScan();
            }
            outcome = ScanStepEnum.DONE;
        } catch (IOException e) {
            throw new MzkRuntimeException("Incomplete library scan", e);
        } finally {
            libraryScanStatusManager.endLibraryScan(outcome);
        }
    }
}
