package com.sunnysuperman.mountain.validation.validator;

import jakarta.validation.constraints.AssertTrue;

public final class AssertTrueValidator extends AbstractConstraintValidator<AssertTrue> {
    public AssertTrueValidator() {
        super(AssertTrue.class);
    }

    @Override
    protected boolean isValid(Object value, AssertTrue annotation) {
        return value == null || ConstraintValues.require(value, Boolean.class);
    }
}
