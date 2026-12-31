package org.manazeak.manazeak.mapper.library.track;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.entity.dto.audio.AudioFileContainerDto;
import org.manazeak.manazeak.entity.dto.audio.AudioFileHeaderContainerDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedAlbumDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedBandDto;
import org.manazeak.manazeak.entity.dto.library.scan.TrackFileInfo;
import org.manazeak.manazeak.exception.MzkTagException;
import org.mapstruct.factory.Mappers;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TrackTagMapperTest {

    private final TrackTagMapper mapper = Mappers.getMapper(TrackTagMapper.class);
    private final TrackFileInfo file = new TrackFileInfo(Path.of("song.mp3"), 100, 200, true, 42L);
    private final ExtractedAlbumDto album = new ExtractedAlbumDto(Path.of("album"));
    private final ExtractedBandDto band = new ExtractedBandDto(Path.of("band"));
    private final AudioFileContainerDto tags = new AudioFileContainerDto();

    @BeforeEach
    void prepareTags() {
        tags.setFileLocation(file.location());
        tags.setHeaders(new AudioFileHeaderContainerDto());
        tags.setDiscNumber("1");
        tags.setTrackNumber("02");
        tags.setTrackTotal("5");
        tags.setDiskTotal("2");
        tags.setAlbum("First album");
        tags.setAlbumArtist("Band");
        tags.setCompilation("0");
        tags.setDate("2025");
        tags.setReleaseDate("2025-03-01");
    }

    @Test
    void mapsTagsAndRetainsScanIdentity() throws MzkTagException {
        tags.setArtist("Alice; Bob");
        tags.setComposer("Chris");
        tags.getHeaders().setTrackLength(123.5);

        var track = mapper.mapTrack(tags, file, album, band);

        assertSame(file, track.getFileInfo());
        assertEquals(2, track.getTrackNumber());
        assertEquals(List.of("Alice", "Bob"), track.getArtists());
        assertEquals("Chris", track.getComposers().getFirst().getName());
        assertTrue(track.getGenres().isEmpty());
        assertEquals(123.5, track.getDuration());
        assertEquals(LocalDate.of(2025, 3, 1), album.getReleaseDate());
        assertEquals(5, album.getTrackTotal());
        assertEquals(2, album.getDiscTotal());
        assertEquals("Band", band.getName());
    }

    @Test
    void rejectsMissingTotalsEvenAfterReadingValidAlbumMetadata() throws MzkTagException {
        mapper.mapTrack(tags, file, album, band);
        tags.setTrackTotal("");
        assertThrows(MzkTagException.class, () -> mapper.mapTrack(tags, file, album, band));
        tags.setTrackTotal("5");
        tags.setDiskTotal("");
        assertThrows(MzkTagException.class, () -> mapper.mapTrack(tags, file, album, band));
    }

    @Test
    void rejectsMissingTrackNumberBeforeUpdatingAlbum() {
        tags.setTrackNumber("");
        assertThrows(MzkTagException.class, () -> mapper.mapTrack(tags, file, album, band));
        assertNull(album.getYear());
        assertNull(band.getName());
    }

    @Test
    void keepsMetadataFromFirstValidTrack() throws MzkTagException {
        tags.setReleaseDate("");
        assertThrows(MzkTagException.class, () -> mapper.mapTrack(tags, file, album, band));
        assertNull(album.getTitle());
        assertNull(band.getName());

        tags.setReleaseDate("2025-03-01");
        tags.setAlbum("Valid album");
        mapper.mapTrack(tags, file, album, band);
        tags.setAlbum("Other album");
        tags.setAlbumArtist("Other band");
        mapper.mapTrack(tags, file, album, band);

        assertEquals("Valid album", album.getTitle());
        assertEquals("Band", band.getName());
    }
}
