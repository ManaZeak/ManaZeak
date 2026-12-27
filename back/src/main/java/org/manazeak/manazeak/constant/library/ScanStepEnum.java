package org.manazeak.manazeak.constant.library;

/**
 * Scan stages in display order, followed by the two possible outcomes.
 * Database IDs are stable and do not follow the order of execution.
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

    /** Number of progress stages before the terminal outcomes. */
    public static final int TOTAL_STEPS = DONE.ordinal();

    private final Long scanStatusId;

    ScanStepEnum(Long scanStatusId) {
        this.scanStatusId = scanStatusId;
    }

    /**
     * Converts a stored step ID to its position in the scan sequence.
     *
     * @param stepId database identifier of the current stage
     * @return the one-based display position
     * @throws IllegalArgumentException if the step ID is unknown
     */
    public static int progress(long stepId) {
        for (ScanStepEnum step : values()) {
            if (step.scanStatusId == stepId) {
                return step.ordinal() + 1;
            }
        }
        throw new IllegalArgumentException("Unknown scan step " + stepId);
    }

    /**
     * @return the identifier of this stage or outcome in the scan_step table
     */
    public Long getStepId() {
        return scanStatusId;
    }

}
