package com.sunnysuperman.mountain.validation.validator;

import jakarta.validation.constraints.AssertFalse;

public final class AssertFalseValidator extends AbstractConstraintValidator<AssertFalse> {
    public AssertFalseValidator() {
        super(AssertFalse.class);
    }

    @Override
    protected boolean isValid(Object value, AssertFalse annotation) {
        return value == null || !ConstraintValues.require(value, Boolean.class);
    }
}
