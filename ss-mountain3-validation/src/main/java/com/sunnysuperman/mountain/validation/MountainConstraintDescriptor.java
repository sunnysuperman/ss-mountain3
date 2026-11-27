package com.sunnysuperman.mountain.validation;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintTarget;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.Payload;
import jakarta.validation.ValidationException;
import jakarta.validation.groups.Default;
import jakarta.validation.metadata.ConstraintDescriptor;
import jakarta.validation.metadata.ValidateUnwrappedValue;

final class MountainConstraintDescriptor<A extends Annotation> implements ConstraintDescriptor<A> {
    private static final ClassValue<ConcurrentHashMap<Annotation, MountainConstraintDescriptor<?>>> DESCRIPTORS = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<Annotation, MountainConstraintDescriptor<?>> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    private final A annotation;
    private final Map<String, Object> attributes;
    private final Set<Class<?>> groups;

    MountainConstraintDescriptor(A annotation) {
        this.annotation = annotation;
        Map<String, Object> values = new LinkedHashMap<>();
        for (Method method : annotation.annotationType().getDeclaredMethods()) {
            try {
                values.put(method.getName(), method.invoke(annotation));
            } catch (ReflectiveOperationException exception) {
                throw new ValidationException("Cannot read constraint attribute: " + method.getName(), exception);
            }
        }
        attributes = Map.copyOf(values);
        Class<?>[] declaredGroups = (Class<?>[]) attributes.get("groups");
        groups = declaredGroups == null || declaredGroups.length == 0 ? Set.of(Default.class)
                : Set.copyOf(Arrays.asList(declaredGroups));
    }

    @Override
    public <U> U unwrap(Class<U> type) {
        if (type.isInstance(this)) {
            return type.cast(this);
        }
        throw new ValidationException("Cannot unwrap constraint descriptor to " + type.getName());
    }

    @Override
    public A getAnnotation() {
        return annotation;
    }

    @Override
    public String getMessageTemplate() {
        return (String) attributes.getOrDefault("message", "");
    }

    @Override
    public Set<Class<?>> getGroups() {
        return groups;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Set<Class<? extends Payload>> getPayload() {
        Class<? extends Payload>[] payload = (Class<? extends Payload>[]) attributes.get("payload");
        return payload == null ? Set.of() : Set.copyOf(Arrays.asList(payload));
    }

    @Override
    public ConstraintTarget getValidationAppliesTo() {
        return (ConstraintTarget) attributes.getOrDefault("validationAppliesTo", ConstraintTarget.IMPLICIT);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Class<? extends ConstraintValidator<A, ?>>> getConstraintValidatorClasses() {
        Constraint constraint = annotation.annotationType().getAnnotation(Constraint.class);
        return constraint == null ? List.of()
                : List.of((Class<? extends ConstraintValidator<A, ?>>[]) constraint.validatedBy());
    }

    @Override
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    @Override
    public Set<ConstraintDescriptor<?>> getComposingConstraints() {
        return Arrays.stream(annotation.annotationType().getAnnotations()).filter(ConstraintSupport::isConstraint)
                .map(MountainConstraintDescriptor::of).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    public boolean isReportAsSingleViolation() {
        return annotation.annotationType().isAnnotationPresent(jakarta.validation.ReportAsSingleViolation.class);
    }

    @Override
    public ValidateUnwrappedValue getValueUnwrapping() {
        return ValidateUnwrappedValue.DEFAULT;
    }

    @SuppressWarnings("unchecked")
    static <A extends Annotation> MountainConstraintDescriptor<A> of(A annotation) {
        return (MountainConstraintDescriptor<A>) DESCRIPTORS.get(annotation.annotationType())
                .computeIfAbsent(annotation, MountainConstraintDescriptor::new);
    }
}
