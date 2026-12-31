package org.manazeak.manazeak.manager.library.integration.track;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.manazeak.manazeak.constant.file.FileExtensionEnum;
import org.manazeak.manazeak.constant.library.moodbar.MoodbarSizeEnum;
import org.manazeak.manazeak.entity.dto.library.integration.track.TrackIntegrationDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedAlbumDto;
import org.manazeak.manazeak.entity.dto.library.scan.ExtractedTrackDto;
import org.manazeak.manazeak.manager.cache.CacheAccessManager;
import org.manazeak.manazeak.manager.library.moodbar.MoodbarManager;
import org.manazeak.manazeak.mapper.library.track.TrackIntegrationMapper;
import org.manazeak.manazeak.util.HashUtil;

import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/**
 * Helper used to contain the tracks before their insertions into the database.
 */
@RequiredArgsConstructor
public class TrackIntegrationHelper {

    @Getter
    private final Map<String, TrackIntegrationDto> tracksByLocation = new HashMap<>();

    private final CacheAccessManager cacheAccessManager;
    private final TrackIntegrationMapper mapper;

    /**
     * Checks if all the moodbars were generated and then set the track mood.
     *
     * @param track The information of the track being integrated.
     */
    private static void setMoodbar(TrackIntegrationDto track) {
        String moodbarMd5 = HashUtil.getMd5HashLower(track.getFileInfo().location());
        // Checking the moodbar for each size, if one size doesn't exist, then no moodbar.
        for (MoodbarSizeEnum size : MoodbarSizeEnum.values()) {
            if (!Files.exists(MoodbarManager.getMoodbarLocation(moodbarMd5, size))) {
                return;
            }
        }

        track.setMoodbar(moodbarMd5 + FileExtensionEnum.WEBP.getExtension());
    }

    public void extractTrack(ExtractedTrackDto extractedTrack, ExtractedAlbumDto extractedAlbum) {
        TrackIntegrationDto track = mapper.toIntegration(extractedTrack, extractedAlbum, cacheAccessManager);
        setMoodbar(track);
        tracksByLocation.put(track.getFileInfo().location(), track);
    }
}
