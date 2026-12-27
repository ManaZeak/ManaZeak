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

    private final Path trackPath;
    private final long modifiedNanos;
    private final long size;
    /** Existing catalogue ID assigned during path comparison, or {@code null} for a new file. */
    private Long trackId;

    private final LocalDateTime lastModificationDate;

    private final LocalDateTime creationDate;

    private final boolean isMp3;

    /**
     * Captures the timestamp at filesystem precision for change detection. Folder dates
     * use the local date and time derived from the same attributes.
     *
     * @param trackPath      absolute path of the audio file
     * @param fileAttributes attributes supplied by the file visitor
     * @param isMp3          whether the file has an MP3 extension
     */
    public ScannedTrackDto(Path trackPath, BasicFileAttributes fileAttributes, boolean isMp3) {
        this.trackPath = trackPath;
        this.modifiedNanos = fileAttributes.lastModifiedTime().to(TimeUnit.NANOSECONDS);
        this.size = fileAttributes.size();
        this.lastModificationDate = DateUtil.parseLocalDateTimeString(fileAttributes.lastModifiedTime().toMillis());
        this.creationDate = DateUtil.parseLocalDateTimeString(fileAttributes.creationTime().toMillis());
        this.isMp3 = isMp3;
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
