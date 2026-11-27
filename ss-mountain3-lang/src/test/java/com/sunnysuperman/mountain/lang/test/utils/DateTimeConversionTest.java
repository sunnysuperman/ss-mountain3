package com.sunnysuperman.mountain.lang.test.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.lang.exception.FormatException;
import com.sunnysuperman.mountain.lang.pagination.MarkerUtils;
import com.sunnysuperman.mountain.lang.utils.Dates;

class DateTimeConversionTest {
    private static final Instant INSTANT = Instant.parse("2024-02-29T12:34:56.123Z");

    @Test
    void convertsTemporalTypesAndEpochMillisToTheSameInstant() {
        assertSame(INSTANT, Dates.parseDate(INSTANT));
        assertEquals(INSTANT, Dates.parseDate(INSTANT.toEpochMilli()));
        assertEquals(INSTANT, Dates.parseDate(Long.toString(INSTANT.toEpochMilli())));
        assertEquals(INSTANT, Dates.parseDate(OffsetDateTime.ofInstant(INSTANT, ZoneOffset.ofHours(8))));
        assertEquals(INSTANT, Dates.parseDate(INSTANT.atZone(ZoneId.of("Europe/Paris"))));
        assertEquals(INSTANT, Dates.parseDate(LocalDateTime.ofInstant(INSTANT, ZoneOffset.UTC), ZoneOffset.UTC));
        assertEquals(INSTANT, Dates.parseDate(Timestamp.from(INSTANT)));
        assertEquals(Instant.parse("2024-02-29T00:00:00Z"), Dates.parseDate(LocalDate.of(2024, 2, 29), ZoneOffset.UTC));
        assertEquals(INSTANT, Dates.parseDate(INSTANT.toString()));
        assertNull(Dates.parseDate(null));
    }

    @Test
    void strictlyParsesDatesAndExplicitFormats() {
        assertEquals(LocalDate.of(2024, 2, 29), Dates.parseDateOnly("2024-02-29"));
        assertEquals(INSTANT.atZone(Dates.DEFAULT_ZONE).toLocalDate(),
                Dates.parseDateOnly(Long.toString(INSTANT.toEpochMilli())));
        assertEquals("2024-02-29", Dates.formatDateOnly(LocalDate.of(2024, 2, 29)));
        assertEquals(INSTANT.atZone(Dates.DEFAULT_ZONE).toLocalDate().toString(), Dates.formatDateOnly(INSTANT));
        assertEquals(Dates.startOfDay(INSTANT), Dates.parseDate("2024/02/29", "yyyy/MM/dd"));
        assertEquals("2024", Dates.format(INSTANT, "yyyy"));
        assertThrows(FormatException.class, () -> Dates.parseDateOnly("2023-02-29"));
        assertThrows(FormatException.class, () -> Dates.parseDate("2023/02/29", "yyyy/MM/dd"));
        assertThrows(FormatException.class, () -> Dates.parseISO8601Date("not-a-date", ZoneOffset.UTC));
    }

    @Test
    void handlesMissingDatesAndLeapYearArithmetic() {
        assertNull(Dates.parseDateOnly(null));
        assertNull(Dates.parseDateOnly(""));
        assertNull(Dates.parseDate("", "yyyy"));
        assertNull(Dates.format(null, "yyyy"));
        assertNull(Dates.formatISO8601Date(null));
        Instant missingInstant = null;
        LocalDate missingDate = null;
        assertNull(Dates.formatDateOnly(missingInstant));
        assertNull(Dates.formatDateOnly(missingDate));
        assertEquals(Instant.parse("2025-02-28T12:34:56.123Z"), Dates.addYear(INSTANT, 1));
        assertEquals(INSTANT.atZone(Dates.DEFAULT_ZONE).toLocalDate().atStartOfDay(Dates.DEFAULT_ZONE).toInstant(),
                Dates.startOfDay(INSTANT));
    }

    @Test
    void preservesMillisecondMarkersAndTheirTieBreaker() {
        String marker = MarkerUtils.getDateMarker(INSTANT, "record-1");
        assertEquals(INSTANT, MarkerUtils.parseDateFromMarker(marker));
        assertEquals(INSTANT, MarkerUtils.parseDateFromMarker(MarkerUtils.getDateMarker(INSTANT)));
        assertEquals(Long.toString(INSTANT.toEpochMilli() / 1000 * 1000), MarkerUtils.getStartDateMarker(INSTANT));
        assertEquals(Long.toString(INSTANT.toEpochMilli() / 1000 * 1000), MarkerUtils.getEndDateMarker(INSTANT));
        Instant minuteEnd = Instant.parse("2024-02-29T12:34:59Z");
        assertEquals(Long.toString(minuteEnd.plusSeconds(1).toEpochMilli()), MarkerUtils.getEndDateMarker(minuteEnd));
    }
}
