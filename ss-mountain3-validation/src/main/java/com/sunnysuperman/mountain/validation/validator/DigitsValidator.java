package com.sunnysuperman.mountain.validation.validator;

import java.math.BigDecimal;
import java.util.function.BiPredicate;

import com.sunnysuperman.mountain.validation.ValidationContext;

import jakarta.validation.ConstraintDeclarationException;
import jakarta.validation.constraints.Digits;

public final class DigitsValidator extends AbstractConstraintValidator<Digits> {
    public DigitsValidator() {
        super(Digits.class);
    }

    @Override
    protected void validateDefinition(Digits annotation) {
        if (annotation.integer() < 0 || annotation.fraction() < 0) {
            throw new ConstraintDeclarationException("Digit limits must not be negative");
        }
    }

    @Override
    protected boolean isValid(Object value, Digits annotation) {
        if (value == null) {
            return true;
        }
        BigDecimal number = ConstraintValues.decimal(value);
        return number != null && Math.max(0, number.precision() - number.scale()) <= annotation.integer()
                && Math.max(0, number.scale()) <= annotation.fraction();
    }

    @Override
    protected BiPredicate<Object, ValidationContext> prepareValidation(Digits annotation) {
        int integer = annotation.integer();
        int fraction = annotation.fraction();
        return (value, _) -> {
            if (value == null) {
                return true;
            }
            BigDecimal number = ConstraintValues.decimal(value);
            return number != null && Math.max(0, number.precision() - number.scale()) <= integer
                    && Math.max(0, number.scale()) <= fraction;
        };
    }
}
