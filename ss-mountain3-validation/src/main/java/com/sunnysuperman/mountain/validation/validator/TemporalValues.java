package com.sunnysuperman.mountain.validation.validator;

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
import java.time.ZonedDateTime;
import java.time.chrono.ChronoLocalDate;

import jakarta.validation.UnexpectedTypeException;

final class TemporalValues {
    private TemporalValues() {
    }

    static int compare(Object value, Clock clock) {
        return switch (value) {
        case Instant instant -> instant.compareTo(clock.instant());
        case ChronoLocalDate date -> Long.compare(date.toEpochDay(), LocalDate.now(clock).toEpochDay());
        case LocalDateTime dateTime -> dateTime.compareTo(LocalDateTime.now(clock));
        case LocalTime time -> time.compareTo(LocalTime.now(clock));
        case MonthDay monthDay -> monthDay.compareTo(MonthDay.now(clock));
        case OffsetDateTime dateTime -> dateTime.toInstant().compareTo(clock.instant());
        case OffsetTime time -> compare(time, OffsetTime.now(clock));
        case Year year -> year.compareTo(Year.now(clock));
        case YearMonth yearMonth -> yearMonth.compareTo(YearMonth.now(clock));
        case ZonedDateTime dateTime -> dateTime.toInstant().compareTo(clock.instant());
        default -> throw new UnexpectedTypeException("Unsupported temporal type: " + value.getClass().getName());
        };
    }

    private static int compare(OffsetTime value, OffsetTime now) {
        if (value.isBefore(now)) {
            return -1;
        }
        return value.isAfter(now) ? 1 : 0;
    }
}
