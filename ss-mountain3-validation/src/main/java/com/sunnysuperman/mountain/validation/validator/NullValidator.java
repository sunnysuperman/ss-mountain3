package com.sunnysuperman.mountain.validation.validator;

import jakarta.validation.constraints.Null;

public final class NullValidator extends AbstractConstraintValidator<Null> {
    public NullValidator() {
        super(Null.class);
    }

    @Override
    protected boolean isValid(Object value, Null annotation) {
        return value == null;
    }
}
