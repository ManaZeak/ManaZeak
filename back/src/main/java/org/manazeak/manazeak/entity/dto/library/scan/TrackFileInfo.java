package org.manazeak.manazeak.entity.dto.library.scan;

import java.nio.file.Path;

/**
 * File attributes captured together during traversal. The catalogue ID is null
 * until the scan matches an existing track or integration allocates a new ID.
 */
public record TrackFileInfo(Path path, long modifiedNanos, long size, boolean mp3, Long trackId) {

    public TrackFileInfo withTrackId(long id) {
        return new TrackFileInfo(path, modifiedNanos, size, mp3, id);
    }

    public String location() {
        return path.toAbsolutePath().toString();
    }
}
