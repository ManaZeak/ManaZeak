package org.manazeak.manazeak.entity.dto.library.scan;

/**
 * Last successfully imported version of a track at a given path.
 *
 * @param id            stable catalogue ID referenced by playlists
 * @param modifiedNanos file modification time in nanoseconds since the epoch, or {@code null} before the first incremental scan
 * @param size          file size in bytes, or {@code null} if the size has never been recorded
 */
public record IndexedTrack(long id, Long modifiedNanos, Long size) {

    /**
     * Checks whether tag extraction can be skipped. A restored file can have an older
     * timestamp, so a change in either direction requires another read.
     *
     * @param file file discovered at the same path
     * @return {@code true} only when both stored attributes are known and unchanged
     */
    public boolean matches(ScannedTrackDto file) {
        return modifiedNanos != null && size != null
                && modifiedNanos == file.getModifiedNanos() && size == file.getSize();
    }
}
