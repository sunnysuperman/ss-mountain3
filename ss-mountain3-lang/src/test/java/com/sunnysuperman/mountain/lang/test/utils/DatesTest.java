package com.sunnysuperman.mountain.lang.test.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatterBuilder;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.lang.utils.Dates;
import com.sunnysuperman.mountain.lang.utils.Str;

class DatesTest {
    @Test
    void testParseISO8601Date() {
        // 空
        assertNull(Dates.parseISO8601Date(null, ZoneId.of("Asia/Shanghai")));
        assertNull(Dates.parseISO8601Date(Str.EMPTY, ZoneId.of("Asia/Shanghai")));
        // 标准时区格式(带毫秒)
        {
            String dateStr = "2023-07-21T14:30:45.123Z";
            assertUTCTime(Dates.parseISO8601Date(dateStr, ZoneId.of("Asia/Shanghai")), "2023-07-21T14:30:45.123Z");
        }
        // 标准时区格式(不带毫秒)
        {
            String dateStr = "2023-07-21T14:30:45Z";
            assertUTCTime(Dates.parseISO8601Date(dateStr, ZoneId.of("Asia/Shanghai")), "2023-07-21T14:30:45.000Z");
        }
        // 带时区偏移的格式(带毫秒)
        {
            Map<String, String> map = Map.of("2023-07-21T14:30:45.123+08:00", "2023-07-21T06:30:45.123Z",
                    "2023-07-21T02:00:45.123+0330", "2023-07-20T22:30:45.123Z", "2023-07-21T02:00:45.123+03",
                    "2023-07-20T23:00:45.123Z", "2023-07-21T14:30:45.123-05:00", "2023-07-21T19:30:45.123Z");
            map.forEach((dateStr, utcDateStr) -> assertUTCTime(
                    Dates.parseISO8601Date(dateStr, ZoneId.of("Asia/Shanghai")), utcDateStr));
        }
        // 带时区偏移的格式(不带毫秒)
        {
            Map<String, String> map = Map.of("2023-07-21T14:30:45+08:00", "2023-07-21T06:30:45.000Z",
                    "2023-07-21T02:00:45+0330", "2023-07-20T22:30:45.000Z", "2023-07-21T02:00:45+03",
                    "2023-07-20T23:00:45.000Z", "2023-07-21T14:30:45-05:00", "2023-07-21T19:30:45.000Z");
            map.forEach((dateStr, utcDateStr) -> assertUTCTime(
                    Dates.parseISO8601Date(dateStr, ZoneId.of("Asia/Shanghai")), utcDateStr));
        }
        // 不带时区的日期时间格式(带毫秒)
        {
            String dateStr = "2023-07-21T14:30:45.123";
            assertUTCTime(Dates.parseISO8601Date(dateStr, ZoneId.of("Asia/Shanghai")), "2023-07-21T06:30:45.123Z");
            assertUTCTime(Dates.parseISO8601Date(dateStr, ZoneId.of("UTC")), "2023-07-21T14:30:45.123Z");
        }
        // 不带时区的日期时间格式(不带毫秒)
        {
            String dateStr = "2023-07-21T14:30:45";
            assertUTCTime(Dates.parseISO8601Date(dateStr, ZoneId.of("Asia/Shanghai")), "2023-07-21T06:30:45.000Z");
            assertUTCTime(Dates.parseISO8601Date(dateStr, ZoneId.of("UTC")), "2023-07-21T14:30:45.000Z");
        }
        // 纯日期
        {
            String dateStr = "2023-07-21";
            assertUTCTime(Dates.parseISO8601Date(dateStr, ZoneId.of("Asia/Shanghai")), "2023-07-20T16:00:00.000Z");
            assertUTCTime(Dates.parseISO8601Date(dateStr, ZoneId.of("UTC")), "2023-07-21T00:00:00.000Z");
        }
    }

    @Test
    void testFormatISO8601Date() {
        Instant date = Dates.parseISO8601Date("2023-07-21T14:30:45.123Z", ZoneId.of("Asia/Shanghai"));
        assertEquals("2023-07-21T14:30:45.123Z", Dates.formatISO8601Date(date));
    }

    @Test
    void testAddMillSeconds() {
        Instant d1 = Dates.parseISO8601Date("2022-10-01T12:13:14+0800", Dates.DEFAULT_ZONE);
        Instant d2 = Dates.addMillSeconds(d1, 5);
        assertEquals(d2, Dates.parseISO8601Date("2022-10-01T12:13:14.005+0800", Dates.DEFAULT_ZONE));
    }

    @Test
    void testAddSeconds() {
        Instant d1 = Dates.parseISO8601Date("2022-10-01T12:13:14+0800", Dates.DEFAULT_ZONE);
        Instant d2 = Dates.addSeconds(d1, 5);
        assertEquals(d2, Dates.parseISO8601Date("2022-10-01T12:13:19+0800", Dates.DEFAULT_ZONE));
    }

    @Test
    void testAddMinutes() {
        Instant d1 = Dates.parseISO8601Date("2022-10-01T12:13:14+0800", Dates.DEFAULT_ZONE);
        Instant d2 = Dates.addMinutes(d1, 5);
        assertEquals(d2, Dates.parseISO8601Date("2022-10-01T12:18:14+0800", Dates.DEFAULT_ZONE));
    }

    @Test
    void testAddHours() {
        Instant d1 = Dates.parseISO8601Date("2022-09-30T12:13:14+0800", Dates.DEFAULT_ZONE);

        Instant d2 = Dates.addHours(d1, 5);
        assertEquals(d2, Dates.parseISO8601Date("2022-09-30T17:13:14+0800", Dates.DEFAULT_ZONE));

        Instant d3 = Dates.addHours(d1, 30);
        assertEquals(d3, Dates.parseISO8601Date("2022-10-01T18:13:14+0800", Dates.DEFAULT_ZONE));
    }

    @Test
    void testAddDays() {
        Instant d1 = Dates.parseISO8601Date("2022-09-30T12:13:14+0800", Dates.DEFAULT_ZONE);

        Instant d2 = Dates.addDays(d1, 5);
        assertEquals(d2, Dates.parseISO8601Date("2022-10-05T12:13:14+0800", Dates.DEFAULT_ZONE));
    }

    @Test
    void testAddMonth() {
        Instant d1 = Dates.parseISO8601Date("2022-01-31T12:13:14+0800", Dates.DEFAULT_ZONE);

        Instant d2 = Dates.addMonth(d1, 1);
        assertEquals(d2, Dates.parseISO8601Date("2022-02-28T12:13:14+0800", Dates.DEFAULT_ZONE));

        Instant d3 = Dates.addMonth(d1, 2);
        assertEquals(d3, Dates.parseISO8601Date("2022-03-31T12:13:14+0800", Dates.DEFAULT_ZONE));

        Instant d4 = Dates.addMonth(d1, 3);
        assertEquals(d4, Dates.parseISO8601Date("2022-04-30T12:13:14+0800", Dates.DEFAULT_ZONE));
    }

    private void assertUTCTime(Instant instant, String expected) {
        assertEquals(expected, new DateTimeFormatterBuilder().appendInstant(3).toFormatter().format(instant));
    }
}
