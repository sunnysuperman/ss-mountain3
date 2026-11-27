package com.sunnysuperman.mountain.lang.test.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.sunnysuperman.mountain.lang.exception.FormatException;
import com.sunnysuperman.mountain.lang.utils.Bool;
import com.sunnysuperman.mountain.lang.utils.Num;

class NumericConversionTest {
    static Stream<Conversion> conversions() {
        return Stream.of(new Conversion(Num::parseByte, (byte) 7, (byte) 7),
                new Conversion(Num::parseByte, 7L, (byte) 7), new Conversion(Num::parseByte, "7", (byte) 7),
                new Conversion(Num::parseByte, true, (byte) 1), new Conversion(Num::parseByte, false, (byte) 0),
                new Conversion(Num::parseShort, (short) 7, (short) 7), new Conversion(Num::parseShort, 7L, (short) 7),
                new Conversion(Num::parseShort, "7", (short) 7), new Conversion(Num::parseInteger, 7, 7),
                new Conversion(Num::parseInteger, 7L, 7), new Conversion(Num::parseInteger, "7", 7),
                new Conversion(Num::parseInteger, true, 1), new Conversion(Num::parseInteger, false, 0),
                new Conversion(Num::parseRoundInteger, 7, 7), new Conversion(Num::parseRoundInteger, 7.6, 8),
                new Conversion(Num::parseRoundInteger, "7.6", 8), new Conversion(Num::parseLong, 7L, 7L),
                new Conversion(Num::parseLong, 7, 7L), new Conversion(Num::parseLong, "7", 7L),
                new Conversion(Num::parseDouble, 7.25, 7.25), new Conversion(Num::parseDouble, 7, 7.0),
                new Conversion(Num::parseDouble, "7.25", 7.25), new Conversion(Num::parseFloat, 7.25f, 7.25f),
                new Conversion(Num::parseFloat, 7, 7.0f), new Conversion(Num::parseFloat, "7.25", 7.25f),
                new Conversion(Num::parseDecimal, new BigDecimal("7.25"), new BigDecimal("7.25")),
                new Conversion(Num::parseDecimal, 7L, new BigDecimal("7")),
                new Conversion(Num::parseDecimal, 7, new BigDecimal("7")),
                new Conversion(Num::parseDecimal, "7.25", new BigDecimal("7.25")));
    }

    @ParameterizedTest
    @MethodSource("conversions")
    void convertsSupportedRepresentationsWithoutChangingTheirValue(Conversion conversion) {
        assertEquals(conversion.expected(), conversion.parser().apply(conversion.input()));
    }

    static Stream<UnaryOperator<Object>> parsers() {
        return Stream.of(Num::parseByte, Num::parseShort, Num::parseInteger, Num::parseRoundInteger, Num::parseLong,
                Num::parseDouble, Num::parseFloat, Num::parseDecimal);
    }

    @ParameterizedTest
    @MethodSource("parsers")
    void distinguishesMissingValuesFromInvalidTypes(UnaryOperator<Object> parser) {
        assertNull(parser.apply(null));
        assertNull(parser.apply(""));
        Object unsupported = new Object();
        assertThrows(FormatException.class, () -> parser.apply(unsupported));
    }

    @Test
    void preservesNumbersOutsideTheIntegerRange() {
        assertEquals(Integer.MIN_VALUE, Num.parseNumber("-2147483648"));
        assertEquals(-2147483649L, Num.parseNumber("-2147483649"));
        assertEquals(Integer.MAX_VALUE, Num.parseNumber("2147483647"));
        assertEquals(2147483648L, Num.parseNumber("2147483648"));
        assertEquals(7.25, Num.parseNumber("7.25"));
        BigDecimal decimal = new BigDecimal("7.25");
        assertSame(decimal, Num.parseNumber(decimal));
        assertNull(Num.parseNumber(null));
        assertNull(Num.parseNumber(""));
    }

    @Test
    void parsesBooleanRepresentationsAndAppliesDefaultsOnlyToMissingValues() {
        for (Object value : List.of(true, "true", "TRUE", "1", 1)) {
            assertTrue(Bool.parse(value));
        }
        for (Object value : List.of(false, "false", "FALSE", "0", 0)) {
            assertFalse(Bool.parse(value));
        }
        assertNull(Bool.parse(null));
        assertNull(Bool.parse(""));
        assertTrue(Bool.parseBoolValue(null, true));
        assertFalse(Bool.parseBoolValue(false, true));
        assertThrows(FormatException.class, () -> Bool.parse("maybe"));
        Object unsupported = new Object();
        assertThrows(FormatException.class, () -> Bool.parse(unsupported));
    }

    record Conversion(UnaryOperator<Object> parser, Object input, Object expected) {
    }
}
