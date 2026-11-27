package com.sunnysuperman.mountain.validation.validator;

import java.math.BigDecimal;

import jakarta.validation.constraints.Positive;

public final class PositiveValidator extends AbstractConstraintValidator<Positive> {
    public PositiveValidator() {
        super(Positive.class);
    }

    @Override
    protected boolean isValid(Object value, Positive annotation) {
        if (value == null) {
            return true;
        }
        BigDecimal number = ConstraintValues.decimal(value);
        return number != null && number.signum() > 0;
    }
}
