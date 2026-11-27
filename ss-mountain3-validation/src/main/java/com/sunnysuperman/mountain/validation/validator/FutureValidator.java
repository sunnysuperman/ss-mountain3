package com.sunnysuperman.mountain.validation.validator;

import java.time.Clock;

import jakarta.validation.constraints.Future;

public final class FutureValidator extends TemporalConstraintValidator<Future> {
    public FutureValidator() {
        this(Clock.systemDefaultZone());
    }

    public FutureValidator(Clock clock) {
        super(Future.class, clock);
    }

    @Override
    protected boolean isValidComparison(int comparison) {
        return comparison > 0;
    }
}
