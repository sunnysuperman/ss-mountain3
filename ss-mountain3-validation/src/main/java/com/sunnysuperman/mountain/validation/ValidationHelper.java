package com.sunnysuperman.mountain.validation;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.sunnysuperman.validation.api.exception.ValidationsException;

import jakarta.validation.ValidationException;
import jakarta.validation.Validator;

/** 手动执行转换、Jakarta 约束校验和 Validated 回调。 */
public final class ValidationHelper {
    private final Validator validator;

    public ValidationHelper(Validator validator) {
        this.validator = Objects.requireNonNull(validator, "validator");
    }

    /**
     * 手动校验对象。 转换生成的 record 副本用于约束校验和回调。
     *
     * @param obj 校验对象，允许为 null
     * @throws ValidationsException 校验失败
     */
    public void validate(Object obj) throws ValidationsException {
        if (obj == null) {
            return;
        }
        try {
            Object value = ConversionProcessor.process(obj);
            validateConstraints(value, Collections.newSetFromMap(new IdentityHashMap<>()));
            ValidatedProcessor.process(value);
        } catch (ValidationException exception) {
            throw new ValidationsException(exception.getMessage(), exception);
        }
    }

    private void validateConstraints(Object value, Set<Object> visited) {
        if (value == null || !visited.add(value)) {
            return;
        }
        // 直接传入容器时，不能依赖 Jakarta Provider 自动级联到元素。
        switch (value) {
        case Optional<?> optional -> validateConstraints(optional.orElse(null), visited);
        case Map<?, ?> map -> validateConstraints(map.values(), visited);
        case Iterable<?> iterable -> {
            for (Object item : iterable) {
                validateConstraints(item, visited);
            }
        }
        case Object[] array -> {
            for (Object item : array) {
                validateConstraints(item, visited);
            }
        }
        default -> ConstraintSupport.throwIfInvalid(validator.validate(value));
        }
    }
}
