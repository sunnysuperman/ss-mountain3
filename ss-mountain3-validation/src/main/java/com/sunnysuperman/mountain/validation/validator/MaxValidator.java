package com.sunnysuperman.mountain.validation.validator;

import java.math.BigDecimal;
import java.util.function.BiPredicate;

import com.sunnysuperman.mountain.validation.ValidationContext;

import jakarta.validation.constraints.Max;

public final class MaxValidator extends AbstractConstraintValidator<Max> {
    public MaxValidator() {
        super(Max.class);
    }

    @Override
    protected boolean isValid(Object value, Max annotation) {
        if (value == null) {
            return true;
        }
        BigDecimal number = ConstraintValues.decimal(value);
        return number != null && number.compareTo(BigDecimal.valueOf(annotation.value())) <= 0;
    }

    @Override
    protected BiPredicate<Object, ValidationContext> prepareValidation(Max annotation) {
        return ConstraintValues.integralBound(annotation.value(), false);
    }
}
