package com.sunnysuperman.mountain.validation.validator;

import java.math.BigDecimal;
import java.util.function.BiPredicate;

import com.sunnysuperman.mountain.validation.ValidationContext;

import jakarta.validation.constraints.Min;

public final class MinValidator extends AbstractConstraintValidator<Min> {
    public MinValidator() {
        super(Min.class);
    }

    @Override
    protected boolean isValid(Object value, Min annotation) {
        if (value == null) {
            return true;
        }
        BigDecimal number = ConstraintValues.decimal(value);
        return number != null && number.compareTo(BigDecimal.valueOf(annotation.value())) >= 0;
    }

    @Override
    protected BiPredicate<Object, ValidationContext> prepareValidation(Min annotation) {
        return ConstraintValues.integralBound(annotation.value(), true);
    }
}
