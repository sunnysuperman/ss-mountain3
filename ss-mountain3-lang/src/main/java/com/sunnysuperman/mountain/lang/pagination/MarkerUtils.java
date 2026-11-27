package com.sunnysuperman.mountain.lang.pagination;

import java.time.Instant;

import com.sunnysuperman.mountain.lang.utils.Num;
import com.sunnysuperman.mountain.lang.utils.Str;

public class MarkerUtils {
    private static final String MIN_DATE_MARKER = "0";

    private static final String MAX_DATE_MARKER = "9999999999999";

    private static final String MIN_LONG_NUM_MARKER = Num.pad(1, 15, true);

    private MarkerUtils() {
    }

    public static int parseOffset(String s) {
        int offsetAsInt = Str.isEmpty(s) ? 0 : Integer.parseInt(s);
        return offsetAsInt < 0 ? 0 : offsetAsInt;
    }

    public static String getDateMarker(Instant date, Object id) {
        return getDateMarker(date.toEpochMilli(), id);
    }

    public static String getDateMarker(long timestamp, Object id) {
        if (id == null) {
            throw new IllegalArgumentException("id");
        }
        return Num.pad(timestamp, 13, true) + "_" + id;
    }

    public static String getDateMarker(Instant date) {
        return getDateMarker(date.toEpochMilli());
    }

    public static String getDateMarker(long timestamp) {
        return Num.pad(timestamp, 13, true);
    }

    public static String getStartDateMarker(Instant date) {
        return getStartDateMarker(date.toEpochMilli());
    }

    public static String getStartDateMarker(long timestamp) {
        long seconds = timestamp / 1000;
        return Num.pad(seconds * 1000L, 13, true);
    }

    public static String getEndDateMarker(Instant date) {
        return getEndDateMarker(date.toEpochMilli());
    }

    public static String getEndDateMarker(long timestamp) {
        long seconds = timestamp / 1000;
        if (seconds % 60 == 59) {
            seconds++;
        }
        return Num.pad(seconds * 1000L, 13, true);
    }

    public static Instant parseDateFromMarker(String marker) {
        return Instant.ofEpochMilli(parseTimestampFromMarker(marker));
    }

    public static long parseTimestampFromMarker(String marker) {
        int offset = marker.indexOf('_');
        return Long.parseLong(offset < 0 ? marker : marker.substring(0, offset));
    }

    public static String getLongNumMarker(long num, Object uid) {
        return Num.pad(num, 15, true) + "_" + uid;
    }

    public static String getMinDateMarker() {
        return MIN_DATE_MARKER;
    }

    public static String getMaxDateMarker() {
        return MAX_DATE_MARKER;
    }

    public static String getMinLongNumMarker() {
        return MIN_LONG_NUM_MARKER;
    }
}
