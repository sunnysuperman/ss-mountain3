package com.sunnysuperman.mountain.cache.converter;

import com.sunnysuperman.mountain.cache.CacheException;

public class FloatConverter implements Converter<Float> {
    private static final FloatConverter INSTANCE = new FloatConverter();

    private FloatConverter() {

    }

    @Override
    public Float deserialize(byte[] value) throws CacheException {
        return Float.parseFloat(Encoder.encode(value));
    }

    @Override
    public byte[] serialize(Float model) throws CacheException {
        return Encoder.encode(model.toString());
    }

    public static final FloatConverter getInstance() {
        return INSTANCE;
    }
}
