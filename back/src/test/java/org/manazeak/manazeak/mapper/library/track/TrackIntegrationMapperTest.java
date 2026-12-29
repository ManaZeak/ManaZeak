package org.manazeak.manazeak.mapper.library.track;

import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.constant.cache.CacheEnum;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedAlbumDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedTrackDto;
import org.manazeak.manazeak.entity.dto.library.scan.TrackFileInfo;
import org.manazeak.manazeak.manager.cache.CacheAccessManager;
import org.mapstruct.factory.Mappers;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TrackIntegrationMapperTest {

    @Test
    void preservesTrackMetadataAndResolvesCachedIds() {
        var cache = mock(CacheAccessManager.class);
        when(cache.getLongValue(CacheEnum.ALBUM_ID_BY_LOCATION, "album")).thenReturn(1L);
        when(cache.getLongValue(CacheEnum.ARTIST_ID_BY_NAME, "Band")).thenReturn(2L);
        when(cache.getLongValue(CacheEnum.GENRE_ID_BY_NAME, "Rock")).thenReturn(3L);
        when(cache.getLongValue(CacheEnum.KEY_ID_BY_NAME, "Am")).thenReturn(4L);

        var album = new ExtractedAlbumDto(Path.of("album"));
        album.setTitle("Album");
        album.setDuration(600);
        var file = new TrackFileInfo(Path.of("album/song.mp3"), 100, 200, true, 42L);
        var track = new ExtractedTrackDto(file);
        track.setTitle("Song");
        track.setDuration(123.5);
        track.setIrsc("USABC2500001");
        track.setArtists(List.of("Band", "", "Band"));
        track.setGenres(List.of("Rock"));
        track.setKeys(List.of("Am"));

        var result = Mappers.getMapper(TrackIntegrationMapper.class).toIntegration(track, album, cache);

        assertSame(file, result.getFileInfo());
        assertEquals("Song", result.getTitle());
        assertEquals(123.5, result.getDuration());
        assertEquals("USABC2500001", result.getIsrc());
        assertEquals(1L, result.getAlbumId());
        assertEquals(Set.of(2L), result.getArtistIds());
        assertEquals(Set.of(3L), result.getGenreIds());
        assertEquals(Set.of(4L), result.getKeyIds());
    }
}
