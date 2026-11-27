package com.sunnysuperman.mountain.validation.validator;

import java.math.BigDecimal;
import java.util.function.BiPredicate;

import com.sunnysuperman.mountain.validation.ValidationContext;

import jakarta.validation.constraints.DecimalMax;

public final class DecimalMaxValidator extends AbstractConstraintValidator<DecimalMax> {
    public DecimalMaxValidator() {
        super(DecimalMax.class);
    }

    @Override
    protected void validateDefinition(DecimalMax annotation) {
        ConstraintValues.bound(annotation.value());
    }

    @Override
    protected boolean isValid(Object value, DecimalMax annotation) {
        if (value == null) {
            return true;
        }
        BigDecimal number = ConstraintValues.decimal(value);
        if (number == null) {
            return false;
        }
        int comparison = number.compareTo(ConstraintValues.bound(annotation.value()));
        return annotation.inclusive() ? comparison <= 0 : comparison < 0;
    }

    @Override
    protected BiPredicate<Object, ValidationContext> prepareValidation(DecimalMax annotation) {
        return ConstraintValues.decimalBound(annotation.value(), annotation.inclusive(), false);
    }
}
