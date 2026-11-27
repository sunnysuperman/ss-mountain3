package com.sunnysuperman.mountain.cache.converter;

import java.nio.charset.StandardCharsets;

import com.sunnysuperman.mountain.cache.CacheException;

public class BoolConverter implements Converter<Boolean> {
    private static final BoolConverter INSTANCE = new BoolConverter();

    private BoolConverter() {
    }

    @Override
    public Boolean deserialize(byte[] value) throws CacheException {
        String s = new String(value, StandardCharsets.UTF_8);
        return s.equals("1");
    }

    @Override
    public byte[] serialize(Boolean model) throws CacheException {
        return (model.booleanValue() ? "1" : "0").getBytes(StandardCharsets.UTF_8);
    }

    public static final BoolConverter getInstance() {
        return INSTANCE;
    }
}
