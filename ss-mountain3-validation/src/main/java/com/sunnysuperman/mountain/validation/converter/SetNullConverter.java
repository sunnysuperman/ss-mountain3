package com.sunnysuperman.mountain.validation.converter;

import com.sunnysuperman.validation.api.Converter;
import com.sunnysuperman.validation.api.SetNull;

public final class SetNullConverter implements Converter<SetNull, Object> {
    @Override
    public Class<SetNull> annotationType() {
        return SetNull.class;
    }

    @Override
    public Class<Object> valueType() {
        return Object.class;
    }

    @Override
    public Object convert(Object value, SetNull annotation) {
        return null;
    }
}
