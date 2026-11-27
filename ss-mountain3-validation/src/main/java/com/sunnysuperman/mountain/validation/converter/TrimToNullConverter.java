package com.sunnysuperman.mountain.validation.converter;

import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.validation.api.Converter;
import com.sunnysuperman.validation.api.TrimToNull;

public final class TrimToNullConverter implements Converter<TrimToNull, String> {
    @Override
    public Class<TrimToNull> annotationType() {
        return TrimToNull.class;
    }

    @Override
    public Class<String> valueType() {
        return String.class;
    }

    @Override
    public String convert(String value, TrimToNull annotation) {
        return Str.trimToNull(value);
    }
}
