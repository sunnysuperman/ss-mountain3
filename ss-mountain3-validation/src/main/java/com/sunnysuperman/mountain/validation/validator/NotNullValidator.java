package com.sunnysuperman.mountain.validation.validator;

import jakarta.validation.constraints.NotNull;

public final class NotNullValidator extends AbstractConstraintValidator<NotNull> {
    public NotNullValidator() {
        super(NotNull.class);
    }

    @Override
    protected boolean isValid(Object value, NotNull annotation) {
        return value != null;
    }
}
