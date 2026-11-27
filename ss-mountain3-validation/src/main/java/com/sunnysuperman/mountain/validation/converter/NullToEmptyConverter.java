package com.sunnysuperman.mountain.validation.converter;

import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.validation.api.Converter;
import com.sunnysuperman.validation.api.NullToEmpty;

public final class NullToEmptyConverter implements Converter<NullToEmpty, String> {
    @Override
    public Class<NullToEmpty> annotationType() {
        return NullToEmpty.class;
    }

    @Override
    public Class<String> valueType() {
        return String.class;
    }

    @Override
    public String convert(String value, NullToEmpty annotation) {
        return Str.nullToEmpty(value);
    }
}
