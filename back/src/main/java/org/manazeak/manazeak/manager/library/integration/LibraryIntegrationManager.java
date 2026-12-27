package org.manazeak.manazeak.manager.library.integration;

import lombok.RequiredArgsConstructor;
import org.manazeak.manazeak.constant.cache.CacheEnum;
import org.manazeak.manazeak.constant.library.LibraryConstant;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedBandDto;
import org.manazeak.manazeak.entity.dto.library.scan.ScannedArtistDto;
import org.manazeak.manazeak.manager.library.integration.artist.ArtistFolderExtractorHelper;
import org.manazeak.manazeak.manager.library.integration.cache.CacheIntegrationInitializer;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

/**
 * Integrate the data contains in the track tags into the database.
 */
@Component
@RequiredArgsConstructor
public class LibraryIntegrationManager {

    private final CacheManager cacheManager;
    private final IntegrationBufferManager integrationBufferManager;
    private final CacheIntegrationInitializer cacheIntegrationInitializer;
    /**
     * The number of artist folder that will be integrated by thread.
     */
    @Value("${app.bufferLength}")
    private int bufferSize;


    /**
     * Integrate the data that has been marked as changed.
     *
     * @param artists The list of folder containing artists.
     */
    public void integrateScannedLibrary(List<ScannedArtistDto> artists) {
        if (bufferSize <= 0) {
            throw new MzkRuntimeException("app.bufferLength must be positive");
        }
        clearAllIntegrationCaches();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            cacheIntegrationInitializer.initCacheIntegration();
            var results = new ExecutorCompletionService<List<ExtractedBandDto>>(executor);
            int packages = Math.ceilDiv(artists.size(), bufferSize);
            int submitted = 0;
            for (int completed = 0; completed < packages; completed++) {
                // Bound both open files and completed batches waiting for the database.
                while (submitted < packages && submitted - completed < LibraryConstant.LIBRARY_SCAN_THREAD_NUMBER) {
                    int start = submitted * bufferSize;
                    var folders = artists.subList(start, Math.min(artists.size(), start + bufferSize));
                    results.submit(() -> extractFolders(folders));
                    submitted++;
                }
                // Only extraction is parallel. All writes participate in the caller's transaction.
                var bands = results.take().get();
                if (!bands.isEmpty()) {
                    integrationBufferManager.integrateBuffer(bands, completed, packages);
                }
            }
        } catch (ExecutionException e) {
            throw new MzkRuntimeException("Library extraction failed", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MzkRuntimeException("Library extraction interrupted", e);
        } finally {
            clearAllIntegrationCaches();
        }
    }

    private List<ExtractedBandDto> extractFolders(List<ScannedArtistDto> folders) {
        List<ExtractedBandDto> bands = new ArrayList<>();
        for (var folder : folders) {
            var band = ArtistFolderExtractorHelper.extractArtistFolder(folder);
            if (band != null) {
                bands.add(band);
            }
        }
        return bands;
    }

    /**
     * Delete all the data that is contained inside the cache in case the cache is not empty.
     */
    private void clearAllIntegrationCaches() {
        // The list of the caches that needs to be cleared.
        CacheEnum[] caches = {CacheEnum.ARTIST_ID_BY_NAME, CacheEnum.ALBUM_ID_BY_LOCATION, CacheEnum.LABEL_ID_BY_NAME,
                CacheEnum.GENRE_ID_BY_NAME, CacheEnum.RECORDING_LOCATION_ID_BY_NAME, CacheEnum.KEY_ID_BY_NAME};
        // Clearing each cache.
        for (CacheEnum cache : caches) {
            CacheEnum.getCache(cache, cacheManager).invalidate();
        }
    }
}
