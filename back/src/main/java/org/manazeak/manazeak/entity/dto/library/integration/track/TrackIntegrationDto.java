package org.manazeak.manazeak.entity.dto.library.integration.track;

import lombok.Data;
import lombok.NonNull;
import org.manazeak.manazeak.entity.dto.library.scan.TrackFileInfo;

import java.util.Set;

/**
 * Contains all the information need to insert a track into the database.
 */
@Data
public class TrackIntegrationDto {

    @NonNull
    private TrackFileInfo fileInfo;
    private String title;
    private Integer discNumber;
    private Integer trackNumber;
    private String isrc;
    private String lyrics;
    private Double bpm;
    private Double duration;
    private String opus;
    private String subtitle;
    private Long albumId;
    private String moodbar;
    private Set<Long> producerIds;
    private Set<Long> artistIds;
    private Set<Long> composerIds;
    private Set<Long> lyricistIds;
    private Set<Long> performerIds;
    private Set<Long> engineerIds;
    private Set<Long> arrangerIds;
    private Set<Long> genreIds;
    private Set<Long> keyIds;

    public Long getTrackId() {
        return fileInfo.trackId();
    }
}
