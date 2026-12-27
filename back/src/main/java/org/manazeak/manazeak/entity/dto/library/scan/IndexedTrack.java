package org.manazeak.manazeak.entity.dto.library.scan;

/** Last successfully imported version of a track at a given path. */
public record IndexedTrack(long id, Long modifiedNanos, Long size) {

    public boolean matches(ScannedTrackDto file) {
        return modifiedNanos != null && size != null
                && modifiedNanos == file.getModifiedNanos() && size == file.getSize();
    }
}
