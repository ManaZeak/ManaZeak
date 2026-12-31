package org.manazeak.manazeak.entity.dto.library.scan;

import lombok.Data;
import org.manazeak.manazeak.util.DateUtil;

import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * File attributes collected during traversal, before reading the audio tags.
 */
@Data
public class ScannedTrackDto {

    private TrackFileInfo fileInfo;

    private final LocalDateTime lastModificationDate;

    private final LocalDateTime creationDate;

    /**
     * Captures the timestamp at filesystem precision for change detection. Folder dates
     * use the local date and time derived from the same attributes.
     *
     * @param trackPath      absolute path of the audio file
     * @param fileAttributes attributes supplied by the file visitor
     * @param isMp3          whether the file has an MP3 extension
     */
    public ScannedTrackDto(Path trackPath, BasicFileAttributes fileAttributes, boolean isMp3) {
        this.fileInfo = new TrackFileInfo(trackPath, fileAttributes.lastModifiedTime().to(TimeUnit.NANOSECONDS),
                fileAttributes.size(), isMp3, null);
        this.lastModificationDate = DateUtil.parseLocalDateTimeString(fileAttributes.lastModifiedTime().toMillis());
        this.creationDate = DateUtil.parseLocalDateTimeString(fileAttributes.creationTime().toMillis());
    }

    /**
     * Get the date of the file that is the most recent.
     *
     * @return The most recent date.
     */
    public LocalDateTime getMostRecentDate() {
        if (lastModificationDate.isAfter(creationDate)) {
            return lastModificationDate;
        } else {
            return creationDate;
        }
    }
}
