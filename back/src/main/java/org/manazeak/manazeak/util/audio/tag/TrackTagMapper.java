package org.manazeak.manazeak.util.audio.tag;

import org.manazeak.manazeak.constant.tag.CompilationTypeEnum;
import org.manazeak.manazeak.entity.dto.audio.AudioFileContainerDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedAlbumDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedBandDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedTrackDto;
import org.manazeak.manazeak.exception.MzkTagException;
import org.manazeak.manazeak.util.CastUtil;
import org.manazeak.manazeak.util.DateUtil;

/**
 * Map the track fields into the different objects.
 */
public final class TrackTagMapper {

    private TrackTagMapper() {

    }

    /**
     * Contains the mapping between the track's tags and the objects.
     *
     * @param fileContainer The information extracted from the tags.
     * @param album         The information about the current album.
     * @param band          The information about the current band.
     * @return The information about the track.
     */
    public static ExtractedTrackDto mapExtractedTrackToObjects(
            AudioFileContainerDto fileContainer,
            ExtractedAlbumDto album,
            ExtractedBandDto band) throws MzkTagException {
        // Reject incomplete tracks before they can supply shared album or artist metadata.
        ExtractedTrackDto track = new ExtractedTrackDto();
        fillTrackInformation(fileContainer, track);
        if (track.getDiscNumber() == null || track.getTrackNumber() == null) {
            throw new MzkTagException("Missing disc or track number", "error.tag.reading", track.getLocation());
        }
        if (album.getTitle() == null) {
            fillAlbumInformation(fileContainer, album);
        }
        if (band.getName() == null) {
            band.setName(fileContainer.getAlbumArtist());
        }
        return track;
    }

    /**
     * Get the information extracted in the track's tags into the album.
     *
     * @param fileContainer the information about information
     * @param album         The information about the album.
     */
    private static void fillAlbumInformation(AudioFileContainerDto fileContainer, ExtractedAlbumDto album) throws MzkTagException {
        album.setDiscTotal(CastUtil.castStringToInt(fileContainer.getDiskTotal()));
        album.setLabel(fileContainer.getLabel());
        album.setYear(fileContainer.getDate());
        album.setReleaseDate(DateUtil.parseString(fileContainer.getReleaseDate(), DateUtil.US_DATE_FORMATTER));
        album.setTrackTotal(CastUtil.castStringToInt(fileContainer.getTrackTotal()));
        album.setEanUpn(fileContainer.getEanUpn());
        album.setCatalogNumber(fileContainer.getCatalogNumber());
        album.setRecordingLocation(fileContainer.getRecordingLocation());
        // Getting the start recording date and the end recording date from the track.
        album.setStartRecordingDate(fileContainer.getStartRecordingDate());
        album.setEndRecordingDate(fileContainer.getEndRecordingDate());
        album.setCompilationCode(CastUtil.castStringToInt(fileContainer.getCompilation()));
        if (album.getReleaseDate() == null
                || CastUtil.castStringToInt(album.getYear()) == null
                || CompilationTypeEnum.getCompilationByCode(album.getCompilationCode()) == null) {
            throw new MzkTagException("Incomplete album tags", "error.tag.reading", fileContainer.getFileLocation());
        }
        album.setTitle(fileContainer.getAlbum());
    }

    /**
     * Get the information extracted from the track's tags.
     *
     * @param fileContainer The extracted data from the track's tag.
     * @param track         The track information.
     */
    private static void fillTrackInformation(AudioFileContainerDto fileContainer, ExtractedTrackDto track) {
        // Getting the track title.
        track.setTitle(fileContainer.getTitle());
        track.setArtists(TagSplitterUtil.splitTag(fileContainer.getArtist()));
        track.setPerformers(TagSplitterUtil.splitTag(fileContainer.getPerformer()));
        track.setComposers(TagSplitterUtil.splitComposer(fileContainer.getComposer()));
        track.setProducers(TagSplitterUtil.splitTag(fileContainer.getProducer()));
        track.setGenres(TagSplitterUtil.splitTag(fileContainer.getGenre()));
        track.setLyricists(TagSplitterUtil.splitTag(fileContainer.getLyricists()));
        track.setEngineers(TagSplitterUtil.splitTag(fileContainer.getEngineers()));
        track.setArrangers(TagSplitterUtil.splitTag(fileContainer.getArranger()));
        track.setKeys(TagSplitterUtil.splitTag(fileContainer.getKey()));
        track.setYear(fileContainer.getDate());
        track.setDiscNumber(CastUtil.castStringToInt(fileContainer.getDiscNumber()));
        track.setTrackNumber(CastUtil.castStringToInt(fileContainer.getTrackNumber()));
        track.setBitrate(fileContainer.getHeaders().getBitrate());
        track.setSampleRate(fileContainer.getHeaders().getSampleRate());
        track.setDuration(fileContainer.getHeaders().getTrackLength());
        track.setSize(fileContainer.getHeaders().getSize());
        track.setLyrics(fileContainer.getLyrics());
        track.setIrsc(fileContainer.getIrsc());
        track.setBpm(fileContainer.getBpm());
        track.setLocation(fileContainer.getFileLocation());
        track.setOpus(fileContainer.getOpus());
        track.setSubtitle(fileContainer.getSubtitle());
    }

}
