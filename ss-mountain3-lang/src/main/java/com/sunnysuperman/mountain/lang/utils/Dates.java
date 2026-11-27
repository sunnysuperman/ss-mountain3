package com.sunnysuperman.mountain.lang.utils;

import java.sql.Timestamp;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalQueries;
import java.util.Locale;

import com.sunnysuperman.mountain.lang.exception.FormatException;

/** 使用指定的应用时区进行不可变的日期时间转换。 */
public final class Dates {
    public static final ZoneId DEFAULT_ZONE = ZoneId.systemDefault();

    public static final ZoneId GMT_ZONE = ZoneOffset.UTC;

    private static final DateTimeFormatter UTC_MILLIS = new DateTimeFormatterBuilder().appendInstant(3)
            .toFormatter(Locale.ROOT);

    private static final DateTimeFormatter[] FORMATTERS = { DateTimeFormatter.ISO_OFFSET_DATE_TIME,
            new DateTimeFormatterBuilder().append(DateTimeFormatter.ISO_LOCAL_DATE).appendLiteral('T')
                    .append(DateTimeFormatter.ISO_LOCAL_TIME).appendPattern("[XXX][XX][X]").toFormatter(Locale.ROOT),
            DateTimeFormatter.ISO_LOCAL_DATE_TIME, DateTimeFormatter.ISO_LOCAL_DATE };

    private Dates() {
    }

    public static Instant addMillSeconds(Instant instant, long millis) {
        return instant.plusMillis(millis);
    }

    public static Instant addSeconds(Instant instant, int seconds) {
        return instant.plusSeconds(seconds);
    }

    public static Instant addMinutes(Instant instant, int minutes) {
        return instant.plus(minutes, ChronoUnit.MINUTES);
    }

    public static Instant addHours(Instant instant, int hours) {
        return instant.plus(hours, ChronoUnit.HOURS);
    }

    public static Instant addDays(Instant instant, int days) {
        return instant.atZone(DEFAULT_ZONE).plusDays(days).toInstant();
    }

    public static Instant addMonth(Instant instant, int months) {
        return instant.atZone(DEFAULT_ZONE).plusMonths(months).toInstant();
    }

    public static Instant addYear(Instant instant, int years) {
        return instant.atZone(DEFAULT_ZONE).plusYears(years).toInstant();
    }

    public static Instant startOfDay(Instant instant) {
        return instant.atZone(DEFAULT_ZONE).toLocalDate().atStartOfDay(DEFAULT_ZONE).toInstant();
    }

    public static Instant parseDate(String value, String pattern) throws FormatException {
        if (Str.isEmpty(value)) {
            return null;
        }
        try {
            return toInstant(getFormat(pattern).parse(value), DEFAULT_ZONE);
        } catch (DateTimeException exception) {
            throw new FormatException("Bad date string: " + value + " for format-" + pattern, exception);
        }
    }

    public static Instant parseDate(Object value, ZoneId zone) throws FormatException {
        ZoneId effectiveZone = zone == null ? DEFAULT_ZONE : zone;
        return switch (value) {
        case null -> null;
        case Instant instant -> instant;
        case LocalDate date -> date.atStartOfDay(effectiveZone).toInstant();
        case LocalDateTime dateTime -> dateTime.atZone(effectiveZone).toInstant();
        case OffsetDateTime dateTime -> dateTime.toInstant();
        case ZonedDateTime dateTime -> dateTime.toInstant();
        case Timestamp timestamp -> timestamp.toInstant();
        case Number number -> Instant.ofEpochMilli(number.longValue());
        default -> parseDateText(value.toString(), effectiveZone);
        };
    }

    public static Instant parseDate(Object value) throws FormatException {
        return parseDate(value, DEFAULT_ZONE);
    }

    public static Instant parseISO8601Date(String value, ZoneId zone) throws FormatException {
        if (Str.isEmpty(value)) {
            return null;
        }
        ZoneId effectiveZone = zone == null ? DEFAULT_ZONE : zone;
        DateTimeException lastFailure = null;
        for (DateTimeFormatter formatter : FORMATTERS) {
            try {
                return toInstant(formatter.parse(value), effectiveZone);
            } catch (DateTimeException exception) {
                lastFailure = exception;
            }
        }
        throw new FormatException("Failed to parse date: " + value, lastFailure);
    }

    public static LocalDate parseDateOnly(String value) throws FormatException {
        if (Str.isEmpty(value)) {
            return null;
        }
        try {
            return Str.isNumeric(value) ? Instant.ofEpochMilli(Long.parseLong(value)).atZone(DEFAULT_ZONE).toLocalDate()
                    : LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeException exception) {
            throw new FormatException("Bad date string: " + value, exception);
        }
    }

    public static String format(Instant instant, String pattern) {
        return instant == null ? null : getFormat(pattern).format(instant);
    }

    public static String formatISO8601Date(Instant instant) {
        return instant == null ? null : UTC_MILLIS.format(instant);
    }

    public static String formatDateOnly(LocalDate date) {
        return date == null ? null : DateTimeFormatter.ISO_LOCAL_DATE.format(date);
    }

    public static String formatDateOnly(Instant instant) {
        return instant == null ? null : formatDateOnly(instant.atZone(DEFAULT_ZONE).toLocalDate());
    }

    public static DateTimeFormatter getFormat(String pattern) {
        return new DateTimeFormatterBuilder().appendPattern(pattern).parseDefaulting(ChronoField.ERA, 1)
                .toFormatter(Locale.ROOT).withResolverStyle(ResolverStyle.STRICT).withZone(DEFAULT_ZONE);
    }

    private static Instant parseDateText(String value, ZoneId zone) {
        return Str.isNumeric(value) ? Instant.ofEpochMilli(Long.parseLong(value)) : parseISO8601Date(value, zone);
    }

    private static Instant toInstant(TemporalAccessor parsed, ZoneId zone) {
        if (parsed.query(TemporalQueries.offset()) != null) {
            return OffsetDateTime.from(parsed).toInstant();
        }
        if (parsed.isSupported(ChronoField.HOUR_OF_DAY)) {
            return LocalDateTime.from(parsed).atZone(zone).toInstant();
        }
        return LocalDate.from(parsed).atStartOfDay(zone).toInstant();
    }
}
