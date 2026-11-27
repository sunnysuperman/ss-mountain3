package com.sunnysuperman.mountain.validation.validator;

import java.time.Clock;

import jakarta.validation.constraints.PastOrPresent;

public final class PastOrPresentValidator extends TemporalConstraintValidator<PastOrPresent> {
    public PastOrPresentValidator() {
        this(Clock.systemDefaultZone());
    }

    public PastOrPresentValidator(Clock clock) {
        super(PastOrPresent.class, clock);
    }

    @Override
    protected boolean isValidComparison(int comparison) {
        return comparison <= 0;
    }
}
