package com.sunnysuperman.mountain.cache.converter;

import com.sunnysuperman.mountain.cache.CacheException;

public class LongConverter implements Converter<Long> {
    private static final LongConverter INSTANCE = new LongConverter();

    private LongConverter() {

    }

    @Override
    public Long deserialize(byte[] value) throws CacheException {
        return Long.parseLong(Encoder.encode(value));
    }

    @Override
    public byte[] serialize(Long model) throws CacheException {
        return Encoder.encode(model.toString());
    }

    public static final LongConverter getInstance() {
        return INSTANCE;
    }
}
