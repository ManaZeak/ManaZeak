package org.manazeak.manazeak.util;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Test the {@link DateUtil} class.
 */
class DateUtilTest {

    /**
     * Test parsing a date with the US formatter.
     */
    @Test
    void parseStringUsFormatTest() {
        LocalDate date = DateUtil.parseString("2024-03-15", DateUtil.US_DATE_FORMATTER);
        Assertions.assertEquals(LocalDate.of(2024, 3, 15), date, "The parsed date didn't match.");
    }

    /**
     * Test parsing a date with the FR formatter.
     */
    @Test
    void parseStringFrFormatTest() {
        LocalDate date = DateUtil.parseString("15/03/2024", DateUtil.FR_DATE_FORMATTER);
        Assertions.assertEquals(LocalDate.of(2024, 3, 15), date, "The parsed date didn't match.");
    }

    /**
     * Test parsing null or empty date string.
     */
    @Test
    void parseStringNullOrEmptyTest() {
        Assertions.assertNull(DateUtil.parseString(null, DateUtil.US_DATE_FORMATTER),
                "Null should return null.");
        Assertions.assertNull(DateUtil.parseString("", DateUtil.US_DATE_FORMATTER),
                "Empty should return null.");
    }

    /**
     * Test parsing a LocalDateTime from epoch millis.
     */
    @Test
    void parseLocalDateTimeStringTest() {
        // 2024-01-01 00:00:00 UTC = 1704067200000 millis
        // Note: this depends on the system timezone, so we just check it's not null
        LocalDateTime dateTime = DateUtil.parseLocalDateTimeString(1704067200000L);
        Assertions.assertNotNull(dateTime, "The parsed date-time shouldn't be null.");
    }

    /**
     * Test parsing null millis.
     */
    @Test
    void parseLocalDateTimeStringNullTest() {
        Assertions.assertNull(DateUtil.parseLocalDateTimeString(null), "Null should return null.");
    }

    /**
     * Test converting a LocalDate to Timestamp.
     */
    @Test
    void getTimeStampFromLocalDateTest() {
        LocalDate date = LocalDate.of(2024, 3, 15);
        Timestamp timestamp = DateUtil.getTimeStamp(date);
        Assertions.assertNotNull(timestamp, "The timestamp shouldn't be null.");
        Assertions.assertEquals(date, timestamp.toLocalDateTime().toLocalDate(),
                "The date in the timestamp didn't match.");
    }

    /**
     * Test converting null LocalDate to Timestamp.
     */
    @Test
    void getTimeStampFromNullLocalDateTest() {
        Assertions.assertNull(DateUtil.getTimeStamp((LocalDate) null), "Null should return null.");
    }

    /**
     * Test converting a LocalDateTime to Timestamp.
     */
    @Test
    void getTimeStampFromLocalDateTimeTest() {
        LocalDateTime dateTime = LocalDateTime.of(2024, 3, 15, 10, 30, 0);
        Timestamp timestamp = DateUtil.getTimeStamp(dateTime);
        Assertions.assertNotNull(timestamp, "The timestamp shouldn't be null.");
        Assertions.assertEquals(dateTime, timestamp.toLocalDateTime(),
                "The date-time in the timestamp didn't match.");
    }

    /**
     * Test converting null LocalDateTime to Timestamp.
     */
    @Test
    void getTimeStampFromNullLocalDateTimeTest() {
        Assertions.assertNull(DateUtil.getTimeStamp((LocalDateTime) null), "Null should return null.");
    }

    /**
     * Test formatting a LocalDateTime.
     */
    @Test
    void formatDateTimeTest() {
        LocalDateTime dateTime = LocalDateTime.of(2024, 3, 15, 10, 30, 45);
        String formatted = DateUtil.formatDateTime(dateTime, DateUtil.US_DATE_FORMATTER);
        Assertions.assertEquals("2024-03-15", formatted, "The formatted date didn't match.");
    }

    /**
     * Test formatting a LocalDate.
     */
    @Test
    void formatDateTest() {
        LocalDate date = LocalDate.of(2024, 3, 15);
        String formatted = DateUtil.formatDate(date, DateUtil.US_DATE_FORMATTER);
        Assertions.assertEquals("2024-03-15", formatted, "The formatted date didn't match.");
    }

    /**
     * Test formatting a FR date.
     */
    @Test
    void formatDateFrTest() {
        LocalDate date = LocalDate.of(2024, 3, 15);
        String formatted = DateUtil.formatDate(date, DateUtil.FR_DATE_FORMATTER);
        Assertions.assertEquals("15/03/2024", formatted, "The formatted date didn't match.");
    }

    /**
     * Test formatting a null LocalDate returns empty string.
     */
    @Test
    void formatDateNullTest() {
        String formatted = DateUtil.formatDate(null, DateUtil.US_DATE_FORMATTER);
        Assertions.assertEquals("", formatted, "Null date should return empty string.");
    }
}
