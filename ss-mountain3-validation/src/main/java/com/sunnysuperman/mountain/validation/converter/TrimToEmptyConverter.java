package com.sunnysuperman.mountain.validation.converter;

import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.validation.api.Converter;
import com.sunnysuperman.validation.api.TrimToEmpty;

public final class TrimToEmptyConverter implements Converter<TrimToEmpty, String> {
    @Override
    public Class<TrimToEmpty> annotationType() {
        return TrimToEmpty.class;
    }

    @Override
    public Class<String> valueType() {
        return String.class;
    }

    @Override
    public String convert(String value, TrimToEmpty annotation) {
        return Str.trimToEmpty(value);
    }
}
