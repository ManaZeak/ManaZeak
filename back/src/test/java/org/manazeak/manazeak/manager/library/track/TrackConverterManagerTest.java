package org.manazeak.manazeak.manager.library.track;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.AbstractManaZeakTest;
import org.manazeak.manazeak.entity.dto.library.artist.ArtistMinimalInfoDto;
import org.manazeak.manazeak.entity.dto.library.genre.GenreMinimalInfoDto;
import org.manazeak.manazeak.entity.dto.library.key.KeyDto;
import org.manazeak.manazeak.entity.dto.library.track.TrackCompleteInfoDbDto;
import org.manazeak.manazeak.entity.dto.library.track.TrackCompleteInfoDto;
import org.manazeak.manazeak.entity.dto.library.track.TrackQueueInfoDto;
import org.manazeak.manazeak.entity.dto.library.track.TrackWithPartialPerformerDto;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

/**
 * Test the {@link TrackConverterManager} class.
 */
class TrackConverterManagerTest extends AbstractManaZeakTest {

    @Autowired
    private TrackConverterManager converterManager;

    /**
     * Test converting a single track with one performer.
     */
    @Test
    void convertSingleTrackTest() {
        TrackWithPartialPerformerDto track = new TrackWithPartialPerformerDto(
                1L, "Track Title", "Performer A", "Album", 180.0, "cover.jpg", "mood123"
        );

        List<TrackQueueInfoDto> result = converterManager.convertTrackPartialPerformerToTrackQueueInfo(List.of(track));

        Assertions.assertEquals(1, result.size(), "There should be one track.");
        TrackQueueInfoDto converted = result.getFirst();
        Assertions.assertEquals(1L, converted.getTrackId(), "The track ID didn't match.");
        Assertions.assertEquals("Track Title", converted.getTitle(), "The title didn't match.");
        Assertions.assertEquals(1, converted.getPerformers().size(), "There should be one performer.");
        Assertions.assertEquals("Performer A", converted.getPerformers().getFirst(), "The performer didn't match.");
        Assertions.assertEquals("Album", converted.getAlbumTitle(), "The album title didn't match.");
        Assertions.assertEquals(180.0, converted.getDuration(), "The duration didn't match.");
    }

    /**
     * Test converting multiple tracks with the same track ID (different performers).
     * The performers should be aggregated into a single track.
     */
    @Test
    void convertTrackWithMultiplePerformersTest() {
        TrackWithPartialPerformerDto track1 = new TrackWithPartialPerformerDto(
                1L, "Track Title", "Performer A", "Album", 180.0, "cover.jpg", "mood123"
        );
        TrackWithPartialPerformerDto track2 = new TrackWithPartialPerformerDto(
                1L, "Track Title", "Performer B", "Album", 180.0, "cover.jpg", "mood123"
        );
        TrackWithPartialPerformerDto track3 = new TrackWithPartialPerformerDto(
                2L, "Another Track", "Performer C", "Album 2", 200.0, "cover2.jpg", "mood456"
        );

        List<TrackQueueInfoDto> result = converterManager.convertTrackPartialPerformerToTrackQueueInfo(
                List.of(track1, track2, track3)
        );

        Assertions.assertEquals(2, result.size(), "There should be two tracks.");

        TrackQueueInfoDto firstTrack = result.getFirst();
        Assertions.assertEquals(1L, firstTrack.getTrackId(), "The first track ID didn't match.");
        Assertions.assertEquals(2, firstTrack.getPerformers().size(),
                "The first track should have two performers.");
        Assertions.assertTrue(firstTrack.getPerformers().contains("Performer A"),
                "Performer A should be in the list.");
        Assertions.assertTrue(firstTrack.getPerformers().contains("Performer B"),
                "Performer B should be in the list.");

        TrackQueueInfoDto secondTrack = result.get(1);
        Assertions.assertEquals(2L, secondTrack.getTrackId(), "The second track ID didn't match.");
        Assertions.assertEquals(1, secondTrack.getPerformers().size(),
                "The second track should have one performer.");
    }

    /**
     * Test converting an empty list.
     */
    @Test
    void convertEmptyListTest() {
        List<TrackQueueInfoDto> result = converterManager.convertTrackPartialPerformerToTrackQueueInfo(List.of());
        Assertions.assertTrue(result.isEmpty(), "The result should be empty.");
    }

    /**
     * Test converting complete track info from a single DB row.
     */
    @Test
    void convertCompleteInfoSingleTrackTest() {
        TrackCompleteInfoDbDto dbTrack = Mockito.mock(TrackCompleteInfoDbDto.class);
        Mockito.when(dbTrack.getTrackId()).thenReturn(1L);
        Mockito.when(dbTrack.getTrackBasicInfo()).thenReturn(
                new TrackCompleteInfoDto(1L, "Track Title", 180.0, "ISRC123", 120.0, "mood123")
        );
        Mockito.when(dbTrack.getPerformer()).thenReturn(
                new ArtistMinimalInfoDto(1L, "Performer A", "perf.jpg", false)
        );
        Mockito.when(dbTrack.getComposer()).thenReturn(null);
        Mockito.when(dbTrack.getLyricist()).thenReturn(null);
        Mockito.when(dbTrack.getProducer()).thenReturn(null);
        Mockito.when(dbTrack.getEngineer()).thenReturn(null);
        Mockito.when(dbTrack.getGenre()).thenReturn(
                new GenreMinimalInfoDto(1L, "Rock", "rock.jpg")
        );
        Mockito.when(dbTrack.getKey()).thenReturn(new KeyDto(1L, "C major"));

        List<TrackCompleteInfoDto> result = converterManager.convertTrackCompleteInfoDbToTrackCompleteInfo(
                List.of(dbTrack)
        );

        Assertions.assertEquals(1, result.size(), "There should be one track.");
        TrackCompleteInfoDto track = result.getFirst();
        Assertions.assertEquals(1L, track.getTrackId(), "The track ID didn't match.");
        Assertions.assertEquals("Track Title", track.getTitle(), "The title didn't match.");
        Assertions.assertEquals(1, track.getPerformers().size(), "There should be one performer.");
        Assertions.assertEquals(1, track.getGenres().size(), "There should be one genre.");
        Assertions.assertEquals(1, track.getKeys().size(), "There should be one key.");
        Assertions.assertTrue(track.getComposers().isEmpty(), "There should be no composers.");
    }

    /**
     * Test converting complete track info from multiple DB rows with the same track ID.
     * Different rows represent different artists (performer, composer, etc.).
     */
    @Test
    void convertCompleteInfoMultipleRowsTest() {
        // First row: track with performer and genre
        TrackCompleteInfoDbDto row1 = Mockito.mock(TrackCompleteInfoDbDto.class);
        Mockito.when(row1.getTrackId()).thenReturn(1L);
        Mockito.when(row1.getTrackBasicInfo()).thenReturn(
                new TrackCompleteInfoDto(1L, "Track Title", 180.0, "ISRC123", 120.0, "mood123")
        );
        Mockito.when(row1.getPerformer()).thenReturn(
                new ArtistMinimalInfoDto(1L, "Performer A", "perf.jpg", false)
        );
        Mockito.when(row1.getComposer()).thenReturn(null);
        Mockito.when(row1.getLyricist()).thenReturn(null);
        Mockito.when(row1.getProducer()).thenReturn(null);
        Mockito.when(row1.getEngineer()).thenReturn(null);
        Mockito.when(row1.getGenre()).thenReturn(
                new GenreMinimalInfoDto(1L, "Rock", "rock.jpg")
        );
        Mockito.when(row1.getKey()).thenReturn(null);

        // Second row: same track, different composer
        TrackCompleteInfoDbDto row2 = Mockito.mock(TrackCompleteInfoDbDto.class);
        Mockito.when(row2.getTrackId()).thenReturn(1L);
        Mockito.when(row2.getTrackBasicInfo()).thenReturn(
                new TrackCompleteInfoDto(1L, "Track Title", 180.0, "ISRC123", 120.0, "mood123")
        );
        Mockito.when(row2.getPerformer()).thenReturn(null);
        Mockito.when(row2.getComposer()).thenReturn(
                new ArtistMinimalInfoDto(2L, "Composer B", "comp.jpg", false)
        );
        Mockito.when(row2.getLyricist()).thenReturn(null);
        Mockito.when(row2.getProducer()).thenReturn(null);
        Mockito.when(row2.getEngineer()).thenReturn(null);
        Mockito.when(row2.getGenre()).thenReturn(null);
        Mockito.when(row2.getKey()).thenReturn(null);

        List<TrackCompleteInfoDto> result = converterManager.convertTrackCompleteInfoDbToTrackCompleteInfo(
                List.of(row1, row2)
        );

        Assertions.assertEquals(1, result.size(), "There should be one track (aggregated).");
        TrackCompleteInfoDto track = result.getFirst();
        Assertions.assertEquals(1L, track.getTrackId(), "The track ID didn't match.");
        Assertions.assertEquals(1, track.getPerformers().size(), "There should be one performer.");
        Assertions.assertEquals(1, track.getComposers().size(), "There should be one composer.");
        Assertions.assertEquals(1, track.getGenres().size(), "There should be one genre.");
    }

    /**
     * Test converting complete track info with multiple different tracks.
     */
    @Test
    void convertCompleteInfoMultipleTracksTest() {
        TrackCompleteInfoDbDto track1 = Mockito.mock(TrackCompleteInfoDbDto.class);
        Mockito.when(track1.getTrackId()).thenReturn(1L);
        Mockito.when(track1.getTrackBasicInfo()).thenReturn(
                new TrackCompleteInfoDto(1L, "Track One", 180.0, "ISRC1", 120.0, "mood1")
        );
        Mockito.when(track1.getPerformer()).thenReturn(
                new ArtistMinimalInfoDto(1L, "Performer A", "perf.jpg", false)
        );
        Mockito.when(track1.getComposer()).thenReturn(null);
        Mockito.when(track1.getLyricist()).thenReturn(null);
        Mockito.when(track1.getProducer()).thenReturn(null);
        Mockito.when(track1.getEngineer()).thenReturn(null);
        Mockito.when(track1.getGenre()).thenReturn(null);
        Mockito.when(track1.getKey()).thenReturn(null);

        TrackCompleteInfoDbDto track2 = Mockito.mock(TrackCompleteInfoDbDto.class);
        Mockito.when(track2.getTrackId()).thenReturn(2L);
        Mockito.when(track2.getTrackBasicInfo()).thenReturn(
                new TrackCompleteInfoDto(2L, "Track Two", 200.0, "ISRC2", 130.0, "mood2")
        );
        Mockito.when(track2.getPerformer()).thenReturn(
                new ArtistMinimalInfoDto(2L, "Performer B", "perf2.jpg", false)
        );
        Mockito.when(track2.getComposer()).thenReturn(null);
        Mockito.when(track2.getLyricist()).thenReturn(null);
        Mockito.when(track2.getProducer()).thenReturn(null);
        Mockito.when(track2.getEngineer()).thenReturn(null);
        Mockito.when(track2.getGenre()).thenReturn(null);
        Mockito.when(track2.getKey()).thenReturn(null);

        List<TrackCompleteInfoDto> result = converterManager.convertTrackCompleteInfoDbToTrackCompleteInfo(
                List.of(track1, track2)
        );

        Assertions.assertEquals(2, result.size(), "There should be two tracks.");
        Assertions.assertEquals(1L, result.get(0).getTrackId(), "The first track ID didn't match.");
        Assertions.assertEquals(2L, result.get(1).getTrackId(), "The second track ID didn't match.");
    }

    /**
     * Test converting an empty list of DB tracks.
     */
    @Test
    void convertCompleteInfoEmptyListTest() {
        List<TrackCompleteInfoDto> result = converterManager.convertTrackCompleteInfoDbToTrackCompleteInfo(List.of());
        Assertions.assertTrue(result.isEmpty(), "The result should be empty.");
    }
}
