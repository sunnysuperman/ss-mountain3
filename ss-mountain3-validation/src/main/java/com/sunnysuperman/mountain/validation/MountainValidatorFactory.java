package com.sunnysuperman.mountain.validation;

import java.util.Objects;

import jakarta.validation.ClockProvider;
import jakarta.validation.ConstraintValidatorFactory;
import jakarta.validation.MessageInterpolator;
import jakarta.validation.ParameterNameProvider;
import jakarta.validation.TraversableResolver;
import jakarta.validation.ValidationException;
import jakarta.validation.ValidatorContext;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.spi.ConfigurationState;
import jakarta.validation.valueextraction.ValueExtractor;

final class MountainValidatorFactory implements ValidatorFactory {
    private final MessageInterpolator interpolator;
    private final TraversableResolver resolver;
    private final ConstraintValidatorFactory constraintFactory;
    private final ParameterNameProvider parameterNames;
    private final ClockProvider clock;

    MountainValidatorFactory(ConfigurationState state) {
        interpolator = Objects.requireNonNull(state.getMessageInterpolator());
        resolver = Objects.requireNonNull(state.getTraversableResolver());
        constraintFactory = Objects.requireNonNull(state.getConstraintValidatorFactory());
        parameterNames = Objects.requireNonNull(state.getParameterNameProvider());
        clock = Objects.requireNonNull(state.getClockProvider());
    }

    @Override
    public ValidatorContext usingContext() {
        return new Context(this);
    }

    @Override
    public <T> T unwrap(Class<T> type) {
        if (type.isInstance(this)) {
            return type.cast(this);
        }
        throw new ValidationException("Cannot unwrap Mountain ValidatorFactory to " + type.getName());
    }

    @Override
    public void close() {
        // 工厂不保留资源。
    }

    @Override
    public jakarta.validation.Validator getValidator() {
        return new MountainJakartaValidator(interpolator, resolver, constraintFactory, parameterNames, clock);
    }

    @Override
    public MessageInterpolator getMessageInterpolator() {
        return interpolator;
    }

    @Override
    public TraversableResolver getTraversableResolver() {
        return resolver;
    }

    @Override
    public ConstraintValidatorFactory getConstraintValidatorFactory() {
        return constraintFactory;
    }

    @Override
    public ParameterNameProvider getParameterNameProvider() {
        return parameterNames;
    }

    @Override
    public ClockProvider getClockProvider() {
        return clock;
    }

    private static final class Context implements ValidatorContext {
        private MessageInterpolator interpolator;
        private TraversableResolver resolver;
        private ConstraintValidatorFactory constraintFactory;
        private ParameterNameProvider parameterNames;
        private ClockProvider clock;

        private Context(MountainValidatorFactory factory) {
            interpolator = factory.interpolator;
            resolver = factory.resolver;
            constraintFactory = factory.constraintFactory;
            parameterNames = factory.parameterNames;
            clock = factory.clock;
        }

        @Override
        public ValidatorContext messageInterpolator(MessageInterpolator value) {
            interpolator = Objects.requireNonNull(value);
            return this;
        }

        @Override
        public ValidatorContext traversableResolver(TraversableResolver value) {
            resolver = Objects.requireNonNull(value);
            return this;
        }

        @Override
        public ValidatorContext constraintValidatorFactory(ConstraintValidatorFactory value) {
            constraintFactory = Objects.requireNonNull(value);
            return this;
        }

        @Override
        public ValidatorContext parameterNameProvider(ParameterNameProvider value) {
            parameterNames = Objects.requireNonNull(value);
            return this;
        }

        @Override
        public ValidatorContext clockProvider(ClockProvider value) {
            clock = Objects.requireNonNull(value);
            return this;
        }

        @Override
        public ValidatorContext addValueExtractor(ValueExtractor<?> extractor) {
            throw new ValidationException("Custom value extractors are not supported by Mountain Validation");
        }

        @Override
        public jakarta.validation.Validator getValidator() {
            return new MountainJakartaValidator(interpolator, resolver, constraintFactory, parameterNames, clock);
        }
    }
}
