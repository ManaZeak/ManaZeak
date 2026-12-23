package org.manazeak.manazeak.manager.library.integration.cache;

import lombok.RequiredArgsConstructor;
import org.manazeak.manazeak.constant.cache.CacheEnum;
import org.manazeak.manazeak.daos.track.AlbumDAO;
import org.manazeak.manazeak.daos.track.ArtistDAO;
import org.manazeak.manazeak.daos.track.GenreDAO;
import org.manazeak.manazeak.daos.track.LabelDAO;
import org.manazeak.manazeak.daos.reference.KeyDAO;
import org.manazeak.manazeak.entity.dto.library.integration.album.AlbumLinkerProjection;
import org.manazeak.manazeak.entity.dto.library.integration.artist.ArtistLinkerProjection;
import org.manazeak.manazeak.entity.dto.library.integration.genre.GenreLinkerProjection;
import org.manazeak.manazeak.entity.dto.library.integration.key.KeyLinkerProjection;
import org.manazeak.manazeak.entity.dto.library.integration.label.LabelLinkerProjection;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedAlbumDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedBandDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedTrackDto;
import org.manazeak.manazeak.manager.library.integration.artist.ArtistIntegrationManager;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Initialise all the caches need for the integration of the library.
 */
@Component
@RequiredArgsConstructor
public class CacheIntegrationInitializer implements InitializingBean {

    /**
     * The integration manager for the artists.
     */
    private final ArtistIntegrationManager artistIntegrationManager;

    private final IntegrationCacheFactory cacheFactory;
    private final CacheManager cacheManager;
    private final ArtistDAO artistDAO;
    private final AlbumDAO albumDAO;
    private final LabelDAO labelDAO;
    private final GenreDAO genreDAO;
    private final KeyDAO keyDAO;

    private AbstractIntegrationCacheLoaderManager<ArtistLinkerProjection> artistCacheManager;
    private AbstractIntegrationCacheLoaderManager<AlbumLinkerProjection> albumCacheManager;
    private AbstractIntegrationCacheLoaderManager<LabelLinkerProjection> labelCacheManager;
    private AbstractIntegrationCacheLoaderManager<GenreLinkerProjection> genreCacheManager;
    private AbstractIntegrationCacheLoaderManager<KeyLinkerProjection> keyCacheManager;

    @Override
    public void afterPropertiesSet() {
        artistCacheManager = cacheFactory.create(CacheEnum.ARTIST_ID_BY_NAME, cacheManager, artistDAO::getArtistByNames);
        albumCacheManager = cacheFactory.create(CacheEnum.ALBUM_ID_BY_LOCATION, cacheManager, albumDAO::getAlbumsByLocations);
        labelCacheManager = cacheFactory.create(CacheEnum.LABEL_ID_BY_NAME, cacheManager, labelDAO::getLabelsByNames);
        genreCacheManager = cacheFactory.create(CacheEnum.GENRE_ID_BY_NAME, cacheManager, genreDAO::getGenreByNames);
        keyCacheManager = cacheFactory.create(CacheEnum.KEY_ID_BY_NAME, cacheManager, elements -> keyDAO.getAll());
    }

    /**
     * Initialise the caches that are needed to integrate the data into the database. This operation is done only once at each integration.
     */
    public void initCacheIntegration() {
        // Initialise the tonal keys cache.
        keyCacheManager.addAllElementFromDatabaseToCache();
    }

    /**
     * Initialise the caches needed by the integration.
     *
     * @param bands The information about the extracted tags.
     */
    public void initCacheWithBuffer(List<ExtractedBandDto> bands) {
        Set<String> artistsNames = new HashSet<>();
        Set<String> albumsNames = new HashSet<>();
        Set<String> labelNames = new HashSet<>();
        Set<String> genreNames = new HashSet<>();

        // Iterating through the bands.
        for (ExtractedBandDto band : bands) {
            artistsNames.add(band.getName());
            for (ExtractedAlbumDto album : band.getAlbums()) {
                albumsNames.add(album.getLocation().toString());
                labelNames.add(album.getLabel());
                for (ExtractedTrackDto track : album.getTracks()) {
                    // Adding the artists from the track.
                    artistIntegrationManager.extractArtistNameFromExtractedTrack(track, artistsNames);
                    genreNames.addAll(track.getGenres());
                }
            }
        }

        // Getting the artists in the database that are not present inside the cache.
        artistCacheManager.addElementsFromDatabaseToCache(artistsNames);
        // Getting the albums in the database that are not present inside the cache.
        albumCacheManager.addElementsFromDatabaseToCache(albumsNames);
        // Getting the label in the database that are not present inside the cache.
        labelCacheManager.addElementsFromDatabaseToCache(labelNames);
        // Getting the genre in the database that are not present inside the cache.
        genreCacheManager.addElementsFromDatabaseToCache(genreNames);
    }

}
