package org.manazeak.manazeak.mapper.library.track;

import org.manazeak.manazeak.constant.cache.CacheEnum;
import org.manazeak.manazeak.entity.dto.library.integration.artist.ExtractedComposerDto;
import org.manazeak.manazeak.entity.dto.library.integration.track.TrackIntegrationDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedAlbumDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedTrackDto;
import org.manazeak.manazeak.manager.cache.CacheAccessManager;
import org.manazeak.manazeak.util.FieldUtil;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/** Resolves tag references against the caches populated for the current batch. */
@Mapper
public interface TrackIntegrationMapper {

    @Mapping(target = "title", source = "track.title")
    @Mapping(target = "duration", source = "track.duration")
    @Mapping(target = "isrc", source = "track.irsc")
    @Mapping(target = "albumId", source = "album", qualifiedByName = "albumId")
    @Mapping(target = "moodbar", ignore = true)
    @Mapping(target = "artistIds", source = "track.artists", qualifiedByName = "artistIds")
    @Mapping(target = "performerIds", source = "track.performers", qualifiedByName = "artistIds")
    @Mapping(target = "producerIds", source = "track.producers", qualifiedByName = "artistIds")
    @Mapping(target = "lyricistIds", source = "track.lyricists", qualifiedByName = "artistIds")
    @Mapping(target = "engineerIds", source = "track.engineers", qualifiedByName = "artistIds")
    @Mapping(target = "arrangerIds", source = "track.arrangers", qualifiedByName = "artistIds")
    @Mapping(target = "composerIds", source = "track.composers", qualifiedByName = "composerIds")
    @Mapping(target = "genreIds", source = "track.genres", qualifiedByName = "genreIds")
    @Mapping(target = "keyIds", source = "track.keys", qualifiedByName = "keyIds")
    TrackIntegrationDto toIntegration(ExtractedTrackDto track, ExtractedAlbumDto album,
                                      @Context CacheAccessManager cache);

    @Named("albumId")
    default Long albumId(ExtractedAlbumDto album, @Context CacheAccessManager cache) {
        return cache.getLongValue(CacheEnum.ALBUM_ID_BY_LOCATION, album.getLocation().toString());
    }

    @Named("artistIds")
    default Set<Long> artistIds(Collection<String> names, @Context CacheAccessManager cache) {
        Set<Long> ids = new HashSet<>();
        for (String name : names) {
            if (FieldUtil.checkStringNotEmpty(name)) {
                ids.add(cache.getLongValue(CacheEnum.ARTIST_ID_BY_NAME, name));
            }
        }
        return ids;
    }

    @Named("composerIds")
    default Set<Long> composerIds(Collection<ExtractedComposerDto> composers, @Context CacheAccessManager cache) {
        Set<Long> ids = new HashSet<>();
        for (ExtractedComposerDto composer : composers) {
            ids.add(cache.getLongValue(CacheEnum.ARTIST_ID_BY_NAME, composer.getName()));
        }
        return ids;
    }

    @Named("genreIds")
    default Set<Long> genreIds(Collection<String> names, @Context CacheAccessManager cache) {
        return elementIds(names, CacheEnum.GENRE_ID_BY_NAME, cache);
    }

    @Named("keyIds")
    default Set<Long> keyIds(Collection<String> names, @Context CacheAccessManager cache) {
        return elementIds(names, CacheEnum.KEY_ID_BY_NAME, cache);
    }

    private static Set<Long> elementIds(Collection<String> names, CacheEnum type, CacheAccessManager cache) {
        Set<Long> ids = new HashSet<>();
        for (String name : names) {
            ids.add(cache.getLongValue(type, name));
        }
        return ids;
    }
}
