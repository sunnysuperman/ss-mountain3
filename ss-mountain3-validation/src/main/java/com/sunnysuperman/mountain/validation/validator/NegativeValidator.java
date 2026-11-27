package com.sunnysuperman.mountain.validation.validator;

import java.math.BigDecimal;

import jakarta.validation.constraints.Negative;

public final class NegativeValidator extends AbstractConstraintValidator<Negative> {
    public NegativeValidator() {
        super(Negative.class);
    }

    @Override
    protected boolean isValid(Object value, Negative annotation) {
        if (value == null) {
            return true;
        }
        BigDecimal number = ConstraintValues.decimal(value);
        return number != null && number.signum() < 0;
    }
}
