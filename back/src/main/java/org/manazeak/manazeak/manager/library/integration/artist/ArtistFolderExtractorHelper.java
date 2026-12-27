package org.manazeak.manazeak.manager.library.integration.artist;

import org.manazeak.manazeak.entity.dto.audio.AudioFileContainerDto;
import org.manazeak.manazeak.entity.dto.library.scan.*;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.manazeak.manazeak.exception.MzkTagException;
import org.manazeak.manazeak.util.audio.tag.TagReaderUtil;
import org.manazeak.manazeak.util.audio.tag.TrackTagMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.format.DateTimeParseException;

/**
 * Extract all the tags contained in the track of the folder of an artist folder.
 */
public final class ArtistFolderExtractorHelper {

    private static final Logger LOG = LoggerFactory.getLogger(ArtistFolderExtractorHelper.class);

    private ArtistFolderExtractorHelper() {

    }

    /**
     * Extract an artist folder containing albums and tracks.
     *
     * @param artistFolder artist folder selected for tag extraction
     * @return the artist metadata, or {@code null} when no album yielded a readable track
     */
    public static ExtractedBandDto extractArtistFolder(ScannedArtistDto artistFolder) {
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
            LOG.warn("The artist located at : {} is empty. No album has been extracted.", artistFolder.getArtistPath());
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
    private static ExtractedAlbumDto extractAlbumFolder(ExtractedBandDto band, ScannedAlbumDto scannedAlbum) {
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
            LOG.warn("The album located at : {} is empty. The tracks couldn't be extracted.",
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
    private static ExtractedTrackDto extractTrackFile(ExtractedBandDto band,
                                                      ExtractedAlbumDto album,
                                                      ScannedTrackDto scannedTrack) {
        try {
            // Getting the information from the track tag.
            AudioFileContainerDto fileContainer = TagReaderUtil.extractTagFromAudioFile(scannedTrack.getTrackPath());
            // Mapping the container with the extracted objects.
            ExtractedTrackDto track = TrackTagMapper.mapExtractedTrackToObjects(fileContainer, album, band);
            track.setMp3(scannedTrack.isMp3());
            // Save the matched ID and timestamp only with successfully extracted tags.
            track.setTrackId(scannedTrack.getTrackId());
            track.setModifiedNanos(scannedTrack.getModifiedNanos());
            return track;
        } catch (MzkTagException | NumberFormatException | DateTimeParseException | MzkRuntimeException e) {
            // Keep the previous database version so the next scan can retry this file.
            LOG.warn("Error during the extraction of the track tag : {}", scannedTrack.getTrackPath(), e);
        }
        return null;
    }
}
