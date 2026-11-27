package com.sunnysuperman.mountain.validation.converter;

import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.validation.api.Converter;
import com.sunnysuperman.validation.api.EmptyToNull;

public final class EmptyToNullConverter implements Converter<EmptyToNull, String> {
    @Override
    public Class<EmptyToNull> annotationType() {
        return EmptyToNull.class;
    }

    @Override
    public Class<String> valueType() {
        return String.class;
    }

    @Override
    public String convert(String value, EmptyToNull annotation) {
        return Str.emptyToNull(value);
    }
}
