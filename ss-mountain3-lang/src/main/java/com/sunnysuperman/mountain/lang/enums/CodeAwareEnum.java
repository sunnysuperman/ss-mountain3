package com.sunnysuperman.mountain.lang.enums;

public interface CodeAwareEnum {
    byte code();

    static <T extends CodeAwareEnum> T fromCode(Class<T> type, byte code) {
        for (CodeAwareEnum value : CodeAwareEnumCache.cachedValues(type)) {
            if (value.code() == code) {
                return type.cast(value);
            }
        }
        return null;
    }
}
