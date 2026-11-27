package com.sunnysuperman.mountain.lang.utils;

import java.math.BigDecimal;

import com.sunnysuperman.mountain.lang.exception.FormatException;

public final class Num {
    public static final Byte BYTE_0 = 0;
    public static final Integer INT_0 = 0;
    public static final Long LONG_0 = 0L;

    public static final Byte BYTE_1 = 1;
    public static final Integer INT_1 = 1;
    public static final Long LONG_1 = 1L;

    private Num() {
    }

    public static Number parseNumber(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number;
        }
        String text = value.toString();
        if (text.isEmpty()) {
            return null;
        }
        if (text.indexOf('.') >= 0) {
            return Double.valueOf(text);
        }
        long parsed = Long.parseLong(text);
        if (parsed < Integer.MIN_VALUE || parsed > Integer.MAX_VALUE) {
            return parsed;
        }
        return (int) parsed;
    }

    public static Byte parseByte(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof Byte matchedByte) {
            return matchedByte;
        }
        if (obj instanceof Number matchedNumber) {
            return Byte.valueOf(matchedNumber.byteValue());
        }
        if (obj instanceof Boolean matchedBoolean) {
            return matchedBoolean.booleanValue() ? (byte) 1 : (byte) 0;
        }
        if (obj instanceof String theString) {
            if (theString.isEmpty()) {
                return null;
            }
            return Byte.valueOf(theString);
        }
        throw new FormatException("Failed to parseByte: " + obj);
    }

    public static byte parseByteValue(Object obj, byte defaultValue) {
        Byte v = parseByte(obj);
        return v == null ? defaultValue : v.byteValue();
    }

    public static Short parseShort(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof Short matchedShort) {
            return matchedShort;
        }
        if (obj instanceof Number matchedNumber) {
            return Short.valueOf(matchedNumber.shortValue());
        }
        if (obj instanceof String theString) {
            if (theString.isEmpty()) {
                return null;
            }
            return Short.valueOf(theString);
        }
        throw new FormatException("Failed to parseShort: " + obj);
    }

    public static short parseShortValue(Object s, short defaultValue) {
        Short v = parseShort(s);
        return v == null ? defaultValue : v.shortValue();
    }

    public static Integer parseInteger(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof Integer matchedInteger) {
            return matchedInteger;
        }
        if (obj instanceof Number matchedNumber) {
            return Integer.valueOf(matchedNumber.intValue());
        }
        if (obj instanceof String theString) {
            if (theString.isEmpty()) {
                return null;
            }
            return Integer.valueOf(theString);
        }
        if (obj instanceof Boolean matchedBoolean) {
            return matchedBoolean.booleanValue() ? 1 : 0;
        }
        throw new FormatException("Failed to parseInteger: " + obj);
    }

    public static Integer parseRoundInteger(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof Integer matchedInteger) {
            return matchedInteger;
        }
        if (obj instanceof Number matchedNumber) {
            double d = matchedNumber.doubleValue();
            return (int) Math.round(d);
        }
        if (obj instanceof String theString) {
            if (theString.isEmpty()) {
                return null;
            }
            double d = Double.parseDouble(theString);
            return (int) Math.round(d);
        }
        throw new FormatException("Failed to parseRoundInteger: " + obj);
    }

    public static int parseIntValue(Object obj, int defaultValue) {
        Integer v = parseInteger(obj);
        return v == null ? defaultValue : v.intValue();
    }

    public static int parseRoundIntValue(Object obj, int defaultValue) {
        Integer v = parseRoundInteger(obj);
        return v == null ? defaultValue : v.intValue();
    }

    public static Long parseLong(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof Long matchedLong) {
            return matchedLong;
        }
        if (obj instanceof Number matchedNumber) {
            return Long.valueOf(matchedNumber.longValue());
        }
        if (obj instanceof String theString) {
            if (theString.isEmpty()) {
                return null;
            }
            return Long.valueOf(theString);
        }
        throw new FormatException("Failed to parseLong: " + obj);
    }

    public static long parseLongValue(Object obj, long defaultValue) {
        Long v = parseLong(obj);
        return v == null ? defaultValue : v.longValue();
    }

    public static Double parseDouble(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof Double matchedDouble) {
            return matchedDouble;
        }
        if (obj instanceof Number) {
            return new BigDecimal(obj.toString()).doubleValue();
        }
        if (obj instanceof String theString) {
            if (theString.isEmpty()) {
                return null;
            }
            return Double.valueOf(theString);
        }
        throw new FormatException("Failed to parseDouble: " + obj);
    }

    public static double parseDoubleValue(Object obj, double defaultValue) {
        Double v = parseDouble(obj);
        return v == null ? defaultValue : v.doubleValue();
    }

    public static Float parseFloat(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof Float matchedFloat) {
            return matchedFloat;
        }
        if (obj instanceof Number) {
            return new BigDecimal(obj.toString()).floatValue();
        }
        if (obj instanceof String theString) {
            if (theString.isEmpty()) {
                return null;
            }
            return Float.valueOf(theString);
        }
        throw new FormatException("Failed to parseFloat: " + obj);
    }

    public static float parseFloatValue(Object obj, float defaultValue) {
        Float v = parseFloat(obj);
        return v == null ? defaultValue : v.floatValue();
    }

    public static BigDecimal parseDecimal(Object obj, BigDecimal defaultValue) {
        if (obj == null) {
            return defaultValue;
        }
        if (obj instanceof BigDecimal matchedBigDecimal) {
            return matchedBigDecimal;
        }
        if (obj instanceof Long matchedLong) {
            return new BigDecimal(matchedLong);
        }
        if (obj instanceof Integer matchedInteger) {
            return new BigDecimal(matchedInteger);
        }
        String s = obj.toString();
        if (s.isEmpty()) {
            return defaultValue;
        }
        try {
            return new BigDecimal(s);
        } catch (Exception ex) {
            throw new FormatException("Failed to parseDecimal: " + obj, ex);
        }
    }

    public static BigDecimal parseDecimal(Object value) {
        return parseDecimal(value, null);
    }

    public static int long2int(long val) {
        return val > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) val;
    }

    public static byte getProgress(double completed, double total) {
        if (completed >= total) {
            return 100;
        }
        return (byte) Math.round(completed * 100 / total);
    }

    public static String pad(Number number, int length, boolean limitToMax) {
        String s = number.toString();
        int padLen = length - s.length();
        if (padLen > 0) {
            StringBuilder buf = new StringBuilder(length);
            for (int i = 0; i < padLen; i++) {
                buf.append('0');
            }
            buf.append(s);
            return buf.toString();
        }
        if (padLen == 0 || !limitToMax) {
            return s;
        }
        StringBuilder buf = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            buf.append('9');
        }
        return buf.toString();
    }

    public static String pad(Number number, int length) {
        return pad(number, length, false);
    }
}
