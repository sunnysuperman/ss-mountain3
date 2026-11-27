package com.sunnysuperman.mountain.validation;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedArrayType;
import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.sunnysuperman.mountain.validation.validator.AssertFalseValidator;
import com.sunnysuperman.mountain.validation.validator.AssertTrueValidator;
import com.sunnysuperman.mountain.validation.validator.DecimalMaxValidator;
import com.sunnysuperman.mountain.validation.validator.DecimalMinValidator;
import com.sunnysuperman.mountain.validation.validator.DigitsValidator;
import com.sunnysuperman.mountain.validation.validator.EmailValidator;
import com.sunnysuperman.mountain.validation.validator.FutureOrPresentValidator;
import com.sunnysuperman.mountain.validation.validator.FutureValidator;
import com.sunnysuperman.mountain.validation.validator.MaxValidator;
import com.sunnysuperman.mountain.validation.validator.MinValidator;
import com.sunnysuperman.mountain.validation.validator.NegativeOrZeroValidator;
import com.sunnysuperman.mountain.validation.validator.NegativeValidator;
import com.sunnysuperman.mountain.validation.validator.NotBlankValidator;
import com.sunnysuperman.mountain.validation.validator.NotEmptyValidator;
import com.sunnysuperman.mountain.validation.validator.NotNullValidator;
import com.sunnysuperman.mountain.validation.validator.NullValidator;
import com.sunnysuperman.mountain.validation.validator.PastOrPresentValidator;
import com.sunnysuperman.mountain.validation.validator.PastValidator;
import com.sunnysuperman.mountain.validation.validator.PatternValidator;
import com.sunnysuperman.mountain.validation.validator.PositiveOrZeroValidator;
import com.sunnysuperman.mountain.validation.validator.PositiveValidator;
import com.sunnysuperman.mountain.validation.validator.SizeValidator;
import com.sunnysuperman.validation.api.exception.ValidationsException;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertFalse;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Negative;
import jakarta.validation.constraints.NegativeOrZero;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

final class ConstraintSupport {
    private static final Map<Class<? extends Annotation>, Validator> BUILT_INS = Map.ofEntries(
            Map.entry(AssertFalse.class, new AssertFalseValidator()),
            Map.entry(AssertTrue.class, new AssertTrueValidator()),
            Map.entry(DecimalMax.class, new DecimalMaxValidator()),
            Map.entry(DecimalMin.class, new DecimalMinValidator()), Map.entry(Digits.class, new DigitsValidator()),
            Map.entry(Email.class, new EmailValidator()), Map.entry(Future.class, new FutureValidator()),
            Map.entry(FutureOrPresent.class, new FutureOrPresentValidator()), Map.entry(Max.class, new MaxValidator()),
            Map.entry(Min.class, new MinValidator()), Map.entry(Negative.class, new NegativeValidator()),
            Map.entry(NegativeOrZero.class, new NegativeOrZeroValidator()),
            Map.entry(NotBlank.class, new NotBlankValidator()), Map.entry(NotEmpty.class, new NotEmptyValidator()),
            Map.entry(NotNull.class, new NotNullValidator()), Map.entry(Null.class, new NullValidator()),
            Map.entry(Past.class, new PastValidator()), Map.entry(PastOrPresent.class, new PastOrPresentValidator()),
            Map.entry(Pattern.class, new PatternValidator()), Map.entry(Positive.class, new PositiveValidator()),
            Map.entry(PositiveOrZero.class, new PositiveOrZeroValidator()), Map.entry(Size.class, new SizeValidator()));

    private static final ClassValue<Optional<Method>> CONSTRAINT_CONTAINER_METHODS = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            return Arrays.stream(type.getDeclaredMethods())
                    .filter(candidate -> candidate.getName().equals("value") && candidate.getReturnType().isArray()
                            && Annotation.class.isAssignableFrom(candidate.getReturnType().getComponentType()))
                    .findFirst();
        }
    };

    private static final ValidationPlans PLANS = new ValidationPlans();

    private ConstraintSupport() {
    }

    static ValidationPlans plans() {
        return PLANS;
    }

    static Validator builtIn(Class<? extends Annotation> type) {
        return BUILT_INS.get(type);
    }

    static boolean isConstraint(Annotation annotation) {
        return annotation.annotationType().isAnnotationPresent(Constraint.class);
    }

    static void throwIfInvalid(Set<? extends ConstraintViolation<?>> violations) {
        if (!violations.isEmpty()) {
            ConstraintViolation<?> first = violations.iterator().next();
            throw new ValidationsException(first.getPropertyPath().toString(), first.getMessage());
        }
    }

    static List<Annotation> expand(Annotation annotation) {
        if (isConstraint(annotation)) {
            return List.of(annotation);
        }
        Method method = CONSTRAINT_CONTAINER_METHODS.get(annotation.annotationType()).orElse(null);
        if (method == null) {
            return List.of();
        }
        try {
            return Arrays.stream((Annotation[]) method.invoke(annotation)).filter(ConstraintSupport::isConstraint)
                    .toList();
        } catch (ReflectiveOperationException exception) {
            throw new ValidationsException("Cannot read constraint container", exception);
        }
    }

    static boolean relevantContainer(AnnotatedType type) {
        if (Arrays.stream(type.getAnnotations())
                .anyMatch(annotation -> annotation.annotationType() == Valid.class || !expand(annotation).isEmpty())) {
            return true;
        }
        if (type instanceof AnnotatedParameterizedType parameterized) {
            return Arrays.stream(parameterized.getAnnotatedActualTypeArguments())
                    .anyMatch(ConstraintSupport::relevantContainer);
        }
        return type instanceof AnnotatedArrayType array && relevantContainer(array.getAnnotatedGenericComponentType());
    }

    static Object read(Object bean, ConstraintProperties.Property property, ValidationContext context) {
        try {
            if (property.accessor() instanceof Field field) {
                return field.get(bean);
            }
            return ((Method) property.accessor()).invoke(bean);
        } catch (IllegalAccessException | InvocationTargetException exception) {
            throw new ValidationsException(
                    "Cannot read constraint property: " + context.canonicalFieldName() + "." + property.name(),
                    exception);
        }
    }
}
