package com.sunnysuperman.mountain.validation.validator;

import java.math.BigDecimal;

import jakarta.validation.constraints.PositiveOrZero;

public final class PositiveOrZeroValidator extends AbstractConstraintValidator<PositiveOrZero> {
    public PositiveOrZeroValidator() {
        super(PositiveOrZero.class);
    }

    @Override
    protected boolean isValid(Object value, PositiveOrZero annotation) {
        if (value == null) {
            return true;
        }
        BigDecimal number = ConstraintValues.decimal(value);
        return number != null && number.signum() >= 0;
    }
}
