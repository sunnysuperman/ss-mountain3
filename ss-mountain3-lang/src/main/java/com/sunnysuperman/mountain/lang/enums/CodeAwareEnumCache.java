package com.sunnysuperman.mountain.lang.enums;

import java.lang.reflect.InvocationTargetException;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;

final class CodeAwareEnumCache {
    private static final ClassValue<CodeAwareEnum[]> VALUES = new ClassValue<>() {
        @Override
        protected CodeAwareEnum[] computeValue(Class<?> type) {
            try {
                return (CodeAwareEnum[]) type.getMethod("values").invoke(null);
            } catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException
                    | NoSuchMethodException | SecurityException e) {
                throw new UnexpectedException(e);
            }
        }
    };

    private CodeAwareEnumCache() {
    }

    static CodeAwareEnum[] cachedValues(Class<?> type) {
        return VALUES.get(type);
    }
}
