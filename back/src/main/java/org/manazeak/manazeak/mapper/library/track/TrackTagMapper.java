package org.manazeak.manazeak.mapper.library.track;

import org.manazeak.manazeak.constant.tag.CompilationTypeEnum;
import org.manazeak.manazeak.entity.dto.audio.AudioFileContainerDto;
import org.manazeak.manazeak.entity.dto.library.integration.artist.ExtractedComposerDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedAlbumDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedBandDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedTrackDto;
import org.manazeak.manazeak.entity.dto.library.scan.TrackFileInfo;
import org.manazeak.manazeak.exception.MzkTagException;
import org.manazeak.manazeak.util.CastUtil;
import org.manazeak.manazeak.util.DateUtil;
import org.manazeak.manazeak.util.audio.tag.TagSplitterUtil;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.time.LocalDate;
import java.util.List;

/** Maps audio tags while keeping the file identity supplied by the scan. */
@Mapper
public abstract class TrackTagMapper {

    /**
     * Maps one track and initializes the shared album and artist metadata from the first usable tags.
     *
     * @param fileContainer The information extracted from the tags.
     * @param fileInfo      The file attributes and ID from the scan.
     * @param album         The information about the current album.
     * @param band          The information about the current band.
     * @return the track metadata ready for integration
     * @throws MzkTagException if required track or album fields are missing
     */
    public ExtractedTrackDto mapTrack(
            AudioFileContainerDto fileContainer,
            TrackFileInfo fileInfo,
            ExtractedAlbumDto album,
            ExtractedBandDto band) throws MzkTagException {
        // Reject incomplete tracks before they can supply shared album or artist metadata.
        ExtractedTrackDto track = toTrack(fileContainer, fileInfo);
        if (track.getDiscNumber() == null || track.getTrackNumber() == null) {
            throw new MzkTagException("Missing disc or track number", "error.tag.reading", fileInfo.location());
        }
        Integer totalTracks = parseNumber(fileContainer.getTrackTotal());
        Integer totalDiscs = parseNumber(fileContainer.getDiskTotal());
        if (totalTracks == null || totalTracks < 1 || totalDiscs == null || totalDiscs < 1) {
            throw new MzkTagException("Missing or invalid track or disc total", "error.tag.reading", fileInfo.location());
        }
        // Reuse the album metadata when a previous track has already supplied it.
        if (album.getTitle() == null) {
            updateAlbum(fileContainer, album);
            if (album.getReleaseDate() == null
                    || CastUtil.castStringToInt(album.getYear()) == null
                    || CompilationTypeEnum.getCompilationByCode(album.getCompilationCode()) == null) {
                throw new MzkTagException("Incomplete album tags", "error.tag.reading", fileContainer.getFileLocation());
            }
            // Leave the title unset on failure so the next track can supply the album metadata.
            album.setTitle(fileContainer.getAlbum());
        }
        // Take the folder artist from the album artist tag, which can differ from the performer.
        if (band.getName() == null) {
            band.setName(fileContainer.getAlbumArtist());
        }
        return track;
    }

    @Mapping(target = "fileInfo", source = "fileInfo")
    @Mapping(target = "artists", source = "tags.artist")
    @Mapping(target = "performers", source = "tags.performer")
    @Mapping(target = "composers", source = "tags.composer")
    @Mapping(target = "producers", source = "tags.producer")
    @Mapping(target = "genres", source = "tags.genre")
    @Mapping(target = "arrangers", source = "tags.arranger")
    @Mapping(target = "keys", source = "tags.key")
    @Mapping(target = "year", source = "tags.date")
    @Mapping(target = "bitrate", source = "tags.headers.bitrate")
    @Mapping(target = "sampleRate", source = "tags.headers.sampleRate")
    @Mapping(target = "duration", source = "tags.headers.trackLength")
    protected abstract ExtractedTrackDto toTrack(AudioFileContainerDto tags, TrackFileInfo fileInfo);

    @Mapping(target = "discTotal", source = "diskTotal")
    @Mapping(target = "year", source = "date")
    @Mapping(target = "compilationCode", source = "compilation")
    @Mapping(target = "title", ignore = true)
    @Mapping(target = "tracks", ignore = true)
    @Mapping(target = "duration", ignore = true)
    protected abstract void updateAlbum(AudioFileContainerDto tags, @MappingTarget ExtractedAlbumDto album);

    protected Integer parseNumber(String value) {
        return CastUtil.castStringToInt(value);
    }

    protected LocalDate parseReleaseDate(String value) {
        return DateUtil.parseString(value, DateUtil.US_DATE_FORMATTER);
    }

    protected List<String> splitTag(String value) {
        return TagSplitterUtil.splitTag(value);
    }

    protected List<ExtractedComposerDto> splitComposer(String value) {
        return TagSplitterUtil.splitComposer(value);
    }
}
