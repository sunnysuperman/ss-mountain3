package com.sunnysuperman.mountain.validation.validator;

import java.math.BigDecimal;
import java.util.function.BiPredicate;

import com.sunnysuperman.mountain.validation.ValidationContext;

import jakarta.validation.constraints.DecimalMin;

public final class DecimalMinValidator extends AbstractConstraintValidator<DecimalMin> {
    public DecimalMinValidator() {
        super(DecimalMin.class);
    }

    @Override
    protected void validateDefinition(DecimalMin annotation) {
        ConstraintValues.bound(annotation.value());
    }

    @Override
    protected boolean isValid(Object value, DecimalMin annotation) {
        if (value == null) {
            return true;
        }
        BigDecimal number = ConstraintValues.decimal(value);
        if (number == null) {
            return false;
        }
        int comparison = number.compareTo(ConstraintValues.bound(annotation.value()));
        return annotation.inclusive() ? comparison >= 0 : comparison > 0;
    }

    @Override
    protected BiPredicate<Object, ValidationContext> prepareValidation(DecimalMin annotation) {
        return ConstraintValues.decimalBound(annotation.value(), annotation.inclusive(), true);
    }
}
