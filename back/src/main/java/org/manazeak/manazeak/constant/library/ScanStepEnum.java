package org.manazeak.manazeak.constant.library;

/**
 * Contains the possible status of a library scan.
 */
public enum ScanStepEnum {
    ENUMERATING_FILES(2L),
    INTEGRATION(3L),
    ALBUM_COVER_EXTRACTION(4L),
    ARTIST_PICTURE_EXTRACTION(5L),
    LABEL_PICTURE_EXTRACTION(7L),
    GENRE_PICTURE_EXTRACTION(8L),
    DONE(6L),
    FAILED(10L);

    public static final int TOTAL_STEPS = DONE.ordinal();

    private final Long scanStatusId;

    ScanStepEnum(Long scanStatusId) {
        this.scanStatusId = scanStatusId;
    }

    public static int progress(long stepId) {
        for (ScanStepEnum step : values()) {
            if (step.scanStatusId == stepId) {
                return step.ordinal() + 1;
            }
        }
        throw new IllegalArgumentException("Unknown scan step " + stepId);
    }

    public Long getStepId() {
        return scanStatusId;
    }

}
