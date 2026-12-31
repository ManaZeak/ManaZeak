package org.manazeak.manazeak.manager.library.integration.artist;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.manazeak.manazeak.entity.dto.audio.AudioFileContainerDto;
import org.manazeak.manazeak.entity.dto.library.scan.*;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.manazeak.manazeak.exception.MzkTagException;
import org.manazeak.manazeak.mapper.library.track.TrackTagMapper;
import org.manazeak.manazeak.util.audio.tag.TagReaderUtil;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeParseException;

/**
 * Extract all the tags contained in the track of the folder of an artist folder.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public final class ArtistFolderExtractorHelper {

    private final TrackTagMapper trackTagMapper;

    /**
     * Extract an artist folder containing albums and tracks.
     *
     * @param artistFolder artist folder selected for tag extraction
     * @return the artist metadata, or {@code null} when no album yielded a readable track
     */
    public ExtractedBandDto extractArtistFolder(ScannedArtistDto artistFolder) {
        // Creating the band object.
        ExtractedBandDto band = new ExtractedBandDto(artistFolder.getArtistPath());
        band.setModificationDate(artistFolder.getLastModificationDate());

        // Going through the album of the artist.
        for (ScannedAlbumDto scannedAlbum : artistFolder.getAlbums()) {
            ExtractedAlbumDto album = extractAlbumFolder(band, scannedAlbum);
            if (album == null) {
                continue;
            }
            band.addExtractedAlbum(album);
        }
        if (band.getAlbums().isEmpty()) {
            log.warn("The artist located at : {} is empty. No album has been extracted.", artistFolder.getArtistPath());
            return null;
        }
        return band;
    }

    /**
     * Extract the information contained in the album folder of an artist.
     *
     * @param band         The information about the band of the album.
     * @param scannedAlbum The information about the album folder.
     * @return the extracted album, or {@code null} if none of its tracks could be read
     */
    private ExtractedAlbumDto extractAlbumFolder(ExtractedBandDto band, ScannedAlbumDto scannedAlbum) {
        // Build the album object.
        ExtractedAlbumDto album = new ExtractedAlbumDto(scannedAlbum.getLocation());
        // Getting the information contained in the tracks.
        for (ScannedTrackDto track : scannedAlbum.getTracks()) {
            ExtractedTrackDto extractedTrack = extractTrackFile(band, album, track);
            // Adding only the track that were successful.
            if (extractedTrack == null) {
                continue;
            }
            album.addTrack(extractedTrack);
        }
        // If the album is empty, we warn the admin about it.
        if (album.getTracks().isEmpty()) {
            log.warn("The album located at : {} is empty. The tracks couldn't be extracted.",
                    scannedAlbum.getLocation());
            return null;
        }
        return album;
    }

    /**
     * Extract the information contained in the track tags.
     *
     * @param band         The information about the band of the track.
     * @param album        The information about the album of the track.
     * @param scannedTrack The FS information about the track.
     * @return the extracted track, or {@code null} when its file or tags cannot be read
     */
    private ExtractedTrackDto extractTrackFile(ExtractedBandDto band,
                                               ExtractedAlbumDto album,
                                               ScannedTrackDto scannedTrack) {
        try {
            // Getting the information from the track tag.
            AudioFileContainerDto fileContainer = TagReaderUtil.extractTagFromAudioFile(scannedTrack.getFileInfo().path());
            return trackTagMapper.mapTrack(fileContainer, scannedTrack.getFileInfo(), album, band);
        } catch (MzkTagException | NumberFormatException | DateTimeParseException | MzkRuntimeException e) {
            // Keep the previous database version so the next scan can retry this file.
            log.warn("Error during the extraction of the track tag : {}. This track will be retried in a future scan.", scannedTrack.getFileInfo().path(), e);
        }
        return null;
    }
}
