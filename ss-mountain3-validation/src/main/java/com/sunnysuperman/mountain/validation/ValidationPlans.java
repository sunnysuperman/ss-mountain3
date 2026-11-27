package com.sunnysuperman.mountain.validation;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.sunnysuperman.validation.api.exception.ValidationsException;

import jakarta.validation.Constraint;
import jakarta.validation.OverridesAttribute;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.Valid;
import jakarta.validation.ValidationException;
import jakarta.validation.groups.Default;

/** 容器元素校验共享的预编译约束元数据。 */
final class ValidationPlans {
    private final ClassValue<ConcurrentHashMap<Annotation, ConstraintStep>> constraints = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<Annotation, ConstraintStep> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    AnnotationPlan annotations(List<Annotation> annotations) {
        List<ConstraintStep> checks = new ArrayList<>();
        boolean cascading = false;
        for (Annotation annotation : annotations) {
            for (Annotation constraint : ConstraintSupport.expand(annotation)) {
                checks.add(constraint(constraint));
            }
            cascading |= annotation.annotationType() == Valid.class;
        }
        return new AnnotationPlan(List.copyOf(checks), cascading);
    }

    ConstraintStep constraint(Annotation annotation) {
        return constraints.get(annotation.annotationType()).computeIfAbsent(annotation,
                source -> compile(source, new HashSet<>(), true));
    }

    private ConstraintStep compile(Annotation annotation, Set<Class<? extends Annotation>> visiting,
            boolean checkGroups) {
        try {
            if (checkGroups && !inDefaultGroup(annotation)) {
                return new ConstraintStep(annotation, (_, _) -> {
                });
            }
            Class<? extends Annotation> type = annotation.annotationType();
            if (!visiting.add(type)) {
                throw new ValidationsException("Cyclic constraint composition: " + type.getName());
            }
            try {
                Validator validator = ConstraintSupport.builtIn(type);
                return new ConstraintStep(annotation,
                        validator == null ? composition(annotation, visiting) : validator.prepare(annotation));
            } finally {
                visiting.remove(type);
            }
        } catch (ValidationsException | ValidationException exception) {
            return new ConstraintStep(annotation, (_, _) -> {
                throw exception;
            });
        }
    }

    private Validator composition(Annotation annotation, Set<Class<? extends Annotation>> visiting) {
        Class<? extends Annotation> type = annotation.annotationType();
        if (Arrays.stream(type.getDeclaredMethods())
                .anyMatch(method -> method.getAnnotationsByType(OverridesAttribute.class).length > 0)) {
            throw new ValidationsException(
                    "Define a Jakarta ConstraintValidator for attribute overrides: " + type.getName());
        }
        Constraint definition = type.getAnnotation(Constraint.class);
        if (definition != null && definition.validatedBy().length != 0) {
            throw new ValidationsException("Define a Jakarta ConstraintValidator for " + type.getName());
        }
        List<ConstraintStep> children = new ArrayList<>();
        for (Annotation child : type.getAnnotations()) {
            for (Annotation expanded : ConstraintSupport.expand(child)) {
                children.add(compile(expanded, visiting, false));
            }
        }
        if (children.isEmpty()) {
            throw new ValidationsException("No supported validator for " + type.getName());
        }
        ConstraintStep[] steps = children.toArray(ConstraintStep[]::new);
        boolean singleViolation = type.isAnnotationPresent(ReportAsSingleViolation.class);
        return (value, context) -> {
            try {
                for (ConstraintStep step : steps) {
                    step.validate(value, context);
                }
            } catch (ValidationsException exception) {
                if (!singleViolation) {
                    throw exception;
                }
                context.setAnnotation(annotation);
                throw context.wrapValidationException(current -> new ContextValidationsException(current,
                        type.getSimpleName() + " constraint violated"));
            }
        };
    }

    private static boolean inDefaultGroup(Annotation annotation) {
        try {
            Class<?>[] groups = (Class<?>[]) annotation.annotationType().getMethod("groups").invoke(annotation);
            return groups.length == 0 || Arrays.asList(groups).contains(Default.class);
        } catch (ReflectiveOperationException exception) {
            throw new ValidationsException("Cannot read constraint groups", exception);
        }
    }

    record ConstraintStep(Annotation annotation, Validator validator) {
        void validate(Object value, ValidationContext context) {
            context.setAnnotation(annotation);
            try {
                validator.validate(value, context);
            } catch (ValidationException exception) {
                throw new ValidationsException("Invalid constraint on " + context.canonicalFieldName(), exception);
            }
        }
    }

    record AnnotationPlan(List<ConstraintStep> constraints, boolean cascading) {
        void validate(Object value, ValidationContext context) {
            for (ConstraintStep constraint : constraints) {
                constraint.validate(value, context);
            }
        }
    }
}
