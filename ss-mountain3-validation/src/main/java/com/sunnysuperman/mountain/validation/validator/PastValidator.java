package com.sunnysuperman.mountain.validation.validator;

import java.time.Clock;

import jakarta.validation.constraints.Past;

public final class PastValidator extends TemporalConstraintValidator<Past> {
    public PastValidator() {
        this(Clock.systemDefaultZone());
    }

    public PastValidator(Clock clock) {
        super(Past.class, clock);
    }

    @Override
    protected boolean isValidComparison(int comparison) {
        return comparison < 0;
    }
}
