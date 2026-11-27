package com.sunnysuperman.mountain.lang.test.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.sunnysuperman.mountain.lang.utils.Str;

class TrimToNullTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { " ", "\t\r\n", "\u2003", " \u2003\t" })
    void convertsBlankStringsToNull(String input) {
        assertNull(Str.trimToNull(input));
    }

    @Test
    void trimsWhitespaceEdgesAndPreservesInteriorWhitespace() {
        assertEquals("a b", Str.trimToNull(" \ta b\r\n"));
        String unchanged = "already normalized";
        assertSame(unchanged, Str.trimToNull(unchanged));
        assertEquals("text", Str.trimToNull(" \u2003text\u2003 "));
    }
}
