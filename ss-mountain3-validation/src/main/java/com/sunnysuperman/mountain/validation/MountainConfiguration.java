package com.sunnysuperman.mountain.validation;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.time.Clock;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import jakarta.validation.BootstrapConfiguration;
import jakarta.validation.ClockProvider;
import jakarta.validation.Configuration;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorFactory;
import jakarta.validation.MessageInterpolator;
import jakarta.validation.ParameterNameProvider;
import jakarta.validation.Path;
import jakarta.validation.TraversableResolver;
import jakarta.validation.ValidationException;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.executable.ExecutableType;
import jakarta.validation.spi.ConfigurationState;
import jakarta.validation.valueextraction.ValueExtractor;

public final class MountainConfiguration implements Configuration<MountainConfiguration>, ConfigurationState {
    private static final MessageInterpolator DEFAULT_INTERPOLATOR = new MountainMessageInterpolator();
    private static final TraversableResolver DEFAULT_RESOLVER = new TraversableResolver() {
        @Override
        public boolean isReachable(Object traversableObject, Path.Node traversableProperty, Class<?> rootBeanType,
                Path pathToTraversableObject, java.lang.annotation.ElementType elementType) {
            return true;
        }

        @Override
        public boolean isCascadable(Object traversableObject, Path.Node traversableProperty, Class<?> rootBeanType,
                Path pathToTraversableObject, java.lang.annotation.ElementType elementType) {
            return true;
        }
    };
    private static final ConstraintValidatorFactory DEFAULT_CONSTRAINT_FACTORY = new ConstraintValidatorFactory() {
        @Override
        public <T extends ConstraintValidator<?, ?>> T getInstance(Class<T> key) {
            try {
                return key.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException exception) {
                throw new ValidationException("Cannot create constraint validator: " + key.getName(), exception);
            }
        }

        @Override
        public void releaseInstance(ConstraintValidator<?, ?> instance) {
            // 默认工厂不保留实例。
        }
    };
    private static final ParameterNameProvider DEFAULT_PARAMETER_NAMES = new ParameterNameProvider() {
        @Override
        public List<String> getParameterNames(Constructor<?> constructor) {
            return Arrays.stream(constructor.getParameters()).map(java.lang.reflect.Parameter::getName).toList();
        }

        @Override
        public List<String> getParameterNames(Method method) {
            return Arrays.stream(method.getParameters()).map(java.lang.reflect.Parameter::getName).toList();
        }
    };
    private static final ClockProvider DEFAULT_CLOCK = Clock::systemDefaultZone;

    private final MountainValidationProvider provider;
    private final Map<String, String> properties = new LinkedHashMap<>();

    private MessageInterpolator interpolator = DEFAULT_INTERPOLATOR;
    private TraversableResolver resolver = DEFAULT_RESOLVER;
    private ConstraintValidatorFactory constraintFactory = DEFAULT_CONSTRAINT_FACTORY;
    private ParameterNameProvider parameterNames = DEFAULT_PARAMETER_NAMES;
    private ClockProvider clock = DEFAULT_CLOCK;
    private boolean ignoreXml;

    MountainConfiguration(MountainValidationProvider provider) {
        this.provider = provider;
    }

    @Override
    public MountainConfiguration ignoreXmlConfiguration() {
        ignoreXml = true;
        return this;
    }

    @Override
    public MountainConfiguration messageInterpolator(MessageInterpolator value) {
        interpolator = Objects.requireNonNull(value);
        return this;
    }

    @Override
    public MountainConfiguration traversableResolver(TraversableResolver value) {
        resolver = Objects.requireNonNull(value);
        return this;
    }

    @Override
    public MountainConfiguration constraintValidatorFactory(ConstraintValidatorFactory value) {
        constraintFactory = Objects.requireNonNull(value);
        return this;
    }

    @Override
    public MountainConfiguration parameterNameProvider(ParameterNameProvider value) {
        parameterNames = Objects.requireNonNull(value);
        return this;
    }

    @Override
    public MountainConfiguration clockProvider(ClockProvider value) {
        clock = Objects.requireNonNull(value);
        return this;
    }

    @Override
    public MountainConfiguration addValueExtractor(ValueExtractor<?> extractor) {
        throw new ValidationException("Custom value extractors are not supported by Mountain Validation");
    }

    @Override
    public MountainConfiguration addMapping(InputStream stream) {
        throw new ValidationException("XML constraint mappings are not supported by Mountain Validation");
    }

    @Override
    public MountainConfiguration addProperty(String name, String value) {
        properties.put(Objects.requireNonNull(name), Objects.requireNonNull(value));
        return this;
    }

    @Override
    public ValidatorFactory buildValidatorFactory() {
        return provider.buildValidatorFactory(this);
    }

    @Override
    public boolean isIgnoreXmlConfiguration() {
        return ignoreXml;
    }

    @Override
    public MessageInterpolator getDefaultMessageInterpolator() {
        return DEFAULT_INTERPOLATOR;
    }

    @Override
    public TraversableResolver getDefaultTraversableResolver() {
        return DEFAULT_RESOLVER;
    }

    @Override
    public ConstraintValidatorFactory getDefaultConstraintValidatorFactory() {
        return DEFAULT_CONSTRAINT_FACTORY;
    }

    @Override
    public ParameterNameProvider getDefaultParameterNameProvider() {
        return DEFAULT_PARAMETER_NAMES;
    }

    @Override
    public ClockProvider getDefaultClockProvider() {
        return DEFAULT_CLOCK;
    }

    @Override
    public BootstrapConfiguration getBootstrapConfiguration() {
        return new MountainBootstrapConfiguration();
    }

    @Override
    public MessageInterpolator getMessageInterpolator() {
        return interpolator;
    }

    @Override
    public Set<InputStream> getMappingStreams() {
        return Set.of();
    }

    @Override
    public Set<ValueExtractor<?>> getValueExtractors() {
        return Set.of();
    }

    @Override
    public ConstraintValidatorFactory getConstraintValidatorFactory() {
        return constraintFactory;
    }

    @Override
    public TraversableResolver getTraversableResolver() {
        return resolver;
    }

    @Override
    public ParameterNameProvider getParameterNameProvider() {
        return parameterNames;
    }

    @Override
    public ClockProvider getClockProvider() {
        return clock;
    }

    @Override
    public Map<String, String> getProperties() {
        return Collections.unmodifiableMap(properties);
    }

    private static final class MountainBootstrapConfiguration implements BootstrapConfiguration {
        @Override
        public String getDefaultProviderClassName() {
            return MountainValidationProvider.class.getName();
        }

        @Override
        public String getConstraintValidatorFactoryClassName() {
            return null;
        }

        @Override
        public String getMessageInterpolatorClassName() {
            return null;
        }

        @Override
        public String getTraversableResolverClassName() {
            return null;
        }

        @Override
        public String getParameterNameProviderClassName() {
            return null;
        }

        @Override
        public String getClockProviderClassName() {
            return null;
        }

        @Override
        public Set<String> getValueExtractorClassNames() {
            return Set.of();
        }

        @Override
        public Set<String> getConstraintMappingResourcePaths() {
            return Set.of();
        }

        @Override
        public boolean isExecutableValidationEnabled() {
            return true;
        }

        @Override
        public Set<ExecutableType> getDefaultValidatedExecutableTypes() {
            return Set.of(ExecutableType.CONSTRUCTORS, ExecutableType.NON_GETTER_METHODS);
        }

        @Override
        public Map<String, String> getProperties() {
            return Map.of();
        }
    }
}
