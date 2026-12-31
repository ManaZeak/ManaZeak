package org.manazeak.manazeak.manager.library.track;

import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.AbstractManaZeakTest;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedBandDto;
import org.manazeak.manazeak.entity.dto.library.scan.LibraryScanResultDto;
import org.manazeak.manazeak.entity.dto.library.scan.ScannedArtistDto;
import org.manazeak.manazeak.manager.library.LibraryScanManager;
import org.manazeak.manazeak.manager.library.integration.artist.ArtistFolderExtractorHelper;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Test the extraction of the track containde in the library.
 */
class TrackExtractorManagerTest extends AbstractManaZeakTest {

    @Autowired
    private LibraryScanManager libraryScanManager;

    @Autowired
    private ArtistFolderExtractorHelper artistFolderExtractorHelper;

    @Test
    void testExtractionLibrary() throws IOException {
        LibraryScanResultDto result = libraryScanManager.scanLibraryFolder();
        // Scanning the library files.
        List<ScannedArtistDto> scannedArtists = result.getArtists();
        // Extracting the tags of the scanned artist.
        List<ExtractedBandDto> bands = new ArrayList<>();
        for (ScannedArtistDto artistFolder : scannedArtists) {
            bands.add(artistFolderExtractorHelper.extractArtistFolder(artistFolder));
        }
        // Checking the extracted data of the bands.
        TrackExtractorVerifHelper.checkExtractedBands(bands);
    }

}
