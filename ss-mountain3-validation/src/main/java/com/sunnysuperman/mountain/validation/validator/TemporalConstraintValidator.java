package com.sunnysuperman.mountain.validation.validator;

import java.lang.annotation.Annotation;
import java.time.Clock;
import java.util.Objects;

abstract class TemporalConstraintValidator<A extends Annotation> extends AbstractConstraintValidator<A> {
    private final Clock clock;

    protected TemporalConstraintValidator(Class<A> annotationType, Clock clock) {
        super(annotationType);
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    protected final boolean isValid(Object value, A annotation) {
        return value == null || isValidComparison(TemporalValues.compare(value, clock));
    }

    protected abstract boolean isValidComparison(int comparison);
}
