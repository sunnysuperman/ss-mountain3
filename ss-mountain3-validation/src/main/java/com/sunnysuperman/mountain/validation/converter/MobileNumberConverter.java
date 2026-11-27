package com.sunnysuperman.mountain.validation.converter;

import com.sunnysuperman.mountain.lang.utils.Str;
import com.sunnysuperman.mountain.validation.validator.MobileNumberUtils;
import com.sunnysuperman.validation.api.Converter;
import com.sunnysuperman.validation.api.MobileNumber;

public final class MobileNumberConverter implements Converter<MobileNumber, String> {
    @Override
    public Class<MobileNumber> annotationType() {
        return MobileNumber.class;
    }

    @Override
    public Class<String> valueType() {
        return String.class;
    }

    @Override
    public String convert(String value, MobileNumber annotation) {
        return MobileNumberUtils.format(Str.trimToNull(value));
    }
}
