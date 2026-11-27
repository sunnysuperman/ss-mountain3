package com.sunnysuperman.mountain.validation.validator;

import java.time.Clock;

import jakarta.validation.constraints.FutureOrPresent;

public final class FutureOrPresentValidator extends TemporalConstraintValidator<FutureOrPresent> {
    public FutureOrPresentValidator() {
        this(Clock.systemDefaultZone());
    }

    public FutureOrPresentValidator(Clock clock) {
        super(FutureOrPresent.class, clock);
    }

    @Override
    protected boolean isValidComparison(int comparison) {
        return comparison >= 0;
    }
}
