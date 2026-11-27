package com.sunnysuperman.mountain.cache.converter;

import java.time.Instant;

import com.sunnysuperman.mountain.cache.CacheException;

public final class DateConverter implements Converter<Instant> {
    private static final DateConverter INSTANCE = new DateConverter();

    private DateConverter() {
        // nope
    }

    @Override
    public Instant deserialize(byte[] value) throws CacheException {
        return Instant.ofEpochMilli(Long.parseLong(Encoder.encode(value)));
    }

    @Override
    public byte[] serialize(Instant model) throws CacheException {
        return Encoder.encode(String.valueOf(model.toEpochMilli()));
    }

    public static DateConverter getInstance() {
        return INSTANCE;
    }
}
