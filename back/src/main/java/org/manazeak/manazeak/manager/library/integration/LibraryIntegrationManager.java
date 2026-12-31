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
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Extracts track tags in parallel and integrates completed batches on the scan thread.
 */
@Component
@RequiredArgsConstructor
public class LibraryIntegrationManager {

    private final ArtistFolderExtractorHelper artistFolderExtractorHelper;
    private final CacheManager cacheManager;
    private final IntegrationBufferManager integrationBufferManager;
    private final CacheIntegrationInitializer cacheIntegrationInitializer;
    /**
     * Maximum number of artist folders in one extraction batch.
     */
    @Value("${app.bufferLength}")
    private int bufferSize;


    /**
     * Splits the changed artist folders into batches and waits for every extraction result.
     * Database writes share the caller's transaction so a failed worker rolls back earlier batches.
     *
     * @param artists folders containing new or modified tracks
     * @throws MzkRuntimeException if the batch size is invalid, a worker fails or the wait is interrupted
     */
    public void integrateScannedLibrary(List<ScannedArtistDto> artists) {
        if (bufferSize <= 0) {
            throw new MzkRuntimeException("app.bufferLength must be positive");
        }
        // Discard identifiers from earlier scans before loading the reference data for this run.
        clearAllIntegrationCaches();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            cacheIntegrationInitializer.initCacheIntegration();
            CompletionService<List<ExtractedBandDto>> results = new ExecutorCompletionService<>(executor);
            int packages = Math.ceilDiv(artists.size(), bufferSize);
            int submitted = 0;
            for (int completed = 0; completed < packages; completed++) {
                // Bound both open files and completed batches waiting for the database.
                while (submitted < packages && submitted - completed < LibraryConstant.LIBRARY_SCAN_THREAD_NUMBER) {
                    int start = submitted * bufferSize;
                    // The last batch may contain fewer folders than the configured buffer size.
                    List<ScannedArtistDto> folders = artists.subList(start, Math.min(artists.size(), start + bufferSize));
                    results.submit(() -> extractFolders(folders));
                    submitted++;
                }
                // Consume batches in completion order while keeping writes on the transaction's thread.
                List<ExtractedBandDto> bands = results.take().get();
                if (!bands.isEmpty()) {
                    integrationBufferManager.integrateBuffer(bands, completed, packages);
                }
            }
        } catch (ExecutionException e) {
            throw new MzkRuntimeException("Library extraction failed", e.getCause());
        } catch (InterruptedException e) {
            // Preserve the interruption for the caller and abort the entire integration.
            Thread.currentThread().interrupt();
            throw new MzkRuntimeException("Library extraction interrupted", e);
        } finally {
            // A rolled-back batch may have cached IDs that never reached the database.
            clearAllIntegrationCaches();
        }
    }

    /**
     * Reads the tags for one batch. An artist with no readable tracks contributes no metadata.
     *
     * @param folders artist folders assigned to this worker
     * @return the artists with at least one successfully extracted track
     */
    private List<ExtractedBandDto> extractFolders(List<ScannedArtistDto> folders) {
        List<ExtractedBandDto> bands = new ArrayList<>();
        for (ScannedArtistDto folder : folders) {
            ExtractedBandDto band = artistFolderExtractorHelper.extractArtistFolder(folder);
            if (band != null) {
                bands.add(band);
            }
        }
        return bands;
    }

    /**
     * Clears the identifier caches used to link entities across extraction batches.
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
