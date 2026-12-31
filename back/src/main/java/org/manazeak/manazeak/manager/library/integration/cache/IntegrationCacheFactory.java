package org.manazeak.manazeak.manager.library.integration.cache;

import org.manazeak.manazeak.constant.cache.CacheEnum;
import org.manazeak.manazeak.entity.dto.library.integration.CacheObject;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Function;

/**
 * Factory for creating {@link AbstractIntegrationCacheLoaderManager} instances.
 * Replaces the need for multiple near-identical cache manager classes.
 */
@Component
public class IntegrationCacheFactory {

    /**
     * Creates a cache loader manager for the given cache and database loader.
     *
     * @param cacheEnum The cache to load into.
     * @param cacheManager The Spring cache manager.
     * @param dbLoader Function that loads objects from the database by their keys.
     * @param <T> The type of the cached objects.
     * @return A configured cache loader manager.
     */
    public <T extends CacheObject> AbstractIntegrationCacheLoaderManager<T> create(
            CacheEnum cacheEnum, CacheManager cacheManager,
            Function<List<String>, List<T>> dbLoader) {
        return new AbstractIntegrationCacheLoaderManager<>() {
            @Override
            protected List<T> getDatabaseObjects(List<String> elements) {
                return dbLoader.apply(elements);
            }

            @Override
            protected Cache getCache() {
                return CacheEnum.getCache(cacheEnum, cacheManager);
            }
        };
    }
}
