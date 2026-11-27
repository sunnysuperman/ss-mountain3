package com.sunnysuperman.mountain.cache.converter;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.cache.CacheException;

class CacheWireFormatTest {
    @Test
    void preservesTheBooleanWireFormat() throws CacheException {
        BoolConverter converter = BoolConverter.getInstance();
        assertArrayEquals(new byte[] { '1' }, converter.serialize(true));
        assertArrayEquals(new byte[] { '0' }, converter.serialize(false));
        assertTrue(converter.deserialize(new byte[] { '1' }));
        assertFalse(converter.deserialize(new byte[] { '0' }));
    }

    @Test
    void readsExistingMillisecondTimestampsAndWritesTheSameBytes() throws CacheException {
        DateConverter converter = DateConverter.getInstance();
        Instant instant = Instant.parse("2026-11-04T01:02:03.456Z");
        byte[] persisted = Long.toString(instant.toEpochMilli()).getBytes(StandardCharsets.UTF_8);
        assertEquals(instant, converter.deserialize(persisted));
        assertArrayEquals(persisted, converter.serialize(instant));
        assertEquals(Instant.EPOCH, converter.deserialize(new byte[] { '0' }));
        assertThrows(NumberFormatException.class, () -> converter.deserialize(new byte[] { 'x' }));
    }

    @Test
    void usesUtf8ForNonAsciiCacheKeysAndValues() throws CacheException {
        String value = "缓存🌄";
        byte[] persisted = value.getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(persisted, Encoder.encode(value));
        assertEquals(value, Encoder.encode(persisted));
        assertEquals(value, Encoder.decode(persisted));
        assertArrayEquals(persisted, StringConverter.getInstance().serialize(value));
        assertEquals(value, StringConverter.getInstance().deserialize(persisted));
    }
}
