package com.sunnysuperman.mountain.validation.validator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.MonthDay;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.Test;

import jakarta.validation.UnexpectedTypeException;

class TemporalValuesTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2024-06-15T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void comparesEverySupportedTemporalTypeAgainstTheClock() {
        assertEquals(0, TemporalValues.compare(CLOCK.instant(), CLOCK));
        assertEquals(-1, TemporalValues.compare(LocalDate.of(2024, 6, 14), CLOCK));
        assertEquals(1, TemporalValues.compare(LocalDateTime.of(2024, 6, 16, 12, 0), CLOCK));
        assertEquals(-1, TemporalValues.compare(LocalTime.of(11, 0), CLOCK));
        assertEquals(1, TemporalValues.compare(MonthDay.of(6, 16), CLOCK));
        assertEquals(0,
                TemporalValues.compare(OffsetDateTime.of(2024, 6, 15, 14, 0, 0, 0, ZoneOffset.ofHours(2)), CLOCK));
        assertEquals(-1, TemporalValues.compare(OffsetTime.of(13, 0, 0, 0, ZoneOffset.ofHours(2)), CLOCK));
        assertEquals(0, TemporalValues.compare(OffsetTime.of(12, 0, 0, 0, ZoneOffset.UTC), CLOCK));
        assertEquals(1, TemporalValues.compare(OffsetTime.of(13, 0, 0, 0, ZoneOffset.UTC), CLOCK));
        assertEquals(-1, TemporalValues.compare(Year.of(2023), CLOCK));
        assertEquals(1, TemporalValues.compare(YearMonth.of(2024, 7), CLOCK));
        assertEquals(0,
                TemporalValues.compare(ZonedDateTime.of(2024, 6, 15, 8, 0, 0, 0, ZoneOffset.ofHours(-4)), CLOCK));
    }

    @Test
    void rejectsUnsupportedTemporalTypes() {
        assertThrows(UnexpectedTypeException.class, () -> TemporalValues.compare("tomorrow", CLOCK));
    }
}
