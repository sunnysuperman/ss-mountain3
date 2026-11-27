package com.sunnysuperman.mountain.cache.converter;

import com.sunnysuperman.mountain.cache.CacheException;

public class IntConverter implements Converter<Integer> {
    private static final IntConverter INSTANCE = new IntConverter();

    private IntConverter() {

    }

    @Override
    public Integer deserialize(byte[] value) throws CacheException {
        return Integer.parseInt(Encoder.encode(value));
    }

    @Override
    public byte[] serialize(Integer model) throws CacheException {
        return Encoder.encode(model.toString());
    }

    public static final IntConverter getInstance() {
        return INSTANCE;
    }
}
