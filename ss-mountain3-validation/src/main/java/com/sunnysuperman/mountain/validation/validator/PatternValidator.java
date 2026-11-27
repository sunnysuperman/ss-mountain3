package com.sunnysuperman.mountain.validation.validator;

import java.util.function.BiPredicate;

import com.sunnysuperman.mountain.validation.ValidationContext;

import jakarta.validation.constraints.Pattern;

public final class PatternValidator extends AbstractConstraintValidator<Pattern> {
    public PatternValidator() {
        super(Pattern.class);
    }

    @Override
    protected void validateDefinition(Pattern annotation) {
        ConstraintValues.pattern(annotation.regexp(), annotation.flags());
    }

    @Override
    protected boolean isValid(Object value, Pattern annotation) {
        return value == null || ConstraintValues.pattern(annotation.regexp(), annotation.flags())
                .matcher(ConstraintValues.require(value, CharSequence.class)).matches();
    }

    @Override
    protected BiPredicate<Object, ValidationContext> prepareValidation(Pattern annotation) {
        java.util.regex.Pattern pattern = ConstraintValues.pattern(annotation.regexp(), annotation.flags());
        return (value, context) -> value == null
                || context.matchesPattern(pattern, ConstraintValues.require(value, CharSequence.class));
    }
}
