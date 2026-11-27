package com.sunnysuperman.mountain.validation.validator;

import java.util.function.BiPredicate;

import com.sunnysuperman.mountain.validation.ValidationContext;

import jakarta.validation.constraints.Size;

public final class SizeValidator extends AbstractConstraintValidator<Size> {
    public SizeValidator() {
        super(Size.class);
    }

    @Override
    protected void validateDefinition(Size annotation) {
        ConstraintValues.range(annotation.min(), annotation.max());
    }

    @Override
    protected boolean isValid(Object value, Size annotation) {
        if (value == null) {
            return true;
        }
        int length = ConstraintValues.size(value);
        return length >= annotation.min() && length <= annotation.max();
    }

    @Override
    protected BiPredicate<Object, ValidationContext> prepareValidation(Size annotation) {
        int min = annotation.min();
        int max = annotation.max();
        return (value, _) -> {
            if (value == null) {
                return true;
            }
            int length = ConstraintValues.size(value);
            return length >= min && length <= max;
        };
    }

    @Override
    protected String message(Size annotation) {
        return "size must be between " + annotation.min() + " and " + annotation.max();
    }
}
