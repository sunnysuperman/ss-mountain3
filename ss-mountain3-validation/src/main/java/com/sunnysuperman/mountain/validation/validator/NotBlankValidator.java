package com.sunnysuperman.mountain.validation.validator;

import jakarta.validation.constraints.NotBlank;

public final class NotBlankValidator extends AbstractConstraintValidator<NotBlank> {
    public NotBlankValidator() {
        super(NotBlank.class);
    }

    @Override
    protected boolean isValid(Object value, NotBlank annotation) {
        return value != null && !ConstraintValues.require(value, CharSequence.class).toString().isBlank();
    }
}
