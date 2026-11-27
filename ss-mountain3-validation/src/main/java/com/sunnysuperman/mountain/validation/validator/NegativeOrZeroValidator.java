package com.sunnysuperman.mountain.validation.validator;

import java.math.BigDecimal;

import jakarta.validation.constraints.NegativeOrZero;

public final class NegativeOrZeroValidator extends AbstractConstraintValidator<NegativeOrZero> {
    public NegativeOrZeroValidator() {
        super(NegativeOrZero.class);
    }

    @Override
    protected boolean isValid(Object value, NegativeOrZero annotation) {
        if (value == null) {
            return true;
        }
        BigDecimal number = ConstraintValues.decimal(value);
        return number != null && number.signum() <= 0;
    }
}
