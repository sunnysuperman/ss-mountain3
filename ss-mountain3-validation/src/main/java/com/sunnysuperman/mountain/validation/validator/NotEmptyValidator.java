package com.sunnysuperman.mountain.validation.validator;

import jakarta.validation.constraints.NotEmpty;

public final class NotEmptyValidator extends AbstractConstraintValidator<NotEmpty> {
    public NotEmptyValidator() {
        super(NotEmpty.class);
    }

    @Override
    protected boolean isValid(Object value, NotEmpty annotation) {
        return value != null && ConstraintValues.size(value) > 0;
    }
}
