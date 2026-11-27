package com.sunnysuperman.mountain.validation.validator;

import java.lang.annotation.Annotation;
import java.util.function.BiPredicate;

import com.sunnysuperman.mountain.validation.ContextValidationsException;
import com.sunnysuperman.mountain.validation.ValidationContext;
import com.sunnysuperman.mountain.validation.Validator;

abstract class AbstractConstraintValidator<A extends Annotation> implements Validator {
    private final Class<A> annotationType;

    protected AbstractConstraintValidator(Class<A> annotationType) {
        this.annotationType = annotationType;
    }

    @Override
    public final void validate(Object value, ValidationContext context) {
        A annotation = annotationType.cast(context.getAnnotation());
        validateDefinition(annotation);
        if (!isValid(value, annotation)) {
            throw context
                    .wrapValidationException(current -> new ContextValidationsException(current, message(annotation)));
        }
    }

    @Override
    public final Validator prepare(Annotation annotation) {
        A definition = annotationType.cast(annotation);
        validateDefinition(definition);
        BiPredicate<Object, ValidationContext> predicate = prepareValidation(definition);
        return (value, context) -> {
            if (!predicate.test(value, context)) {
                throw context.wrapValidationException(
                        current -> new ContextValidationsException(current, message(definition)));
            }
        };
    }

    protected void validateDefinition(A annotation) {
        // 大多数内置约束不需要检查可配置的声明。
    }

    protected abstract boolean isValid(Object value, A annotation);

    protected BiPredicate<Object, ValidationContext> prepareValidation(A annotation) {
        return (value, _) -> isValid(value, annotation);
    }

    protected String message(A annotation) {
        return annotation.annotationType().getSimpleName() + " constraint violated";
    }
}
