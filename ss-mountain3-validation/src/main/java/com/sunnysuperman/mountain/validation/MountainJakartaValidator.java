package com.sunnysuperman.mountain.validation;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.BeanUtils;
import org.springframework.core.ResolvableType;

import com.sunnysuperman.mountain.validation.MountainConstraintViolation.Location;
import com.sunnysuperman.mountain.validation.validator.FutureOrPresentValidator;
import com.sunnysuperman.mountain.validation.validator.FutureValidator;
import com.sunnysuperman.mountain.validation.validator.PastOrPresentValidator;
import com.sunnysuperman.mountain.validation.validator.PastValidator;
import com.sunnysuperman.validation.api.exception.ValidationsException;

import jakarta.validation.ClockProvider;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorFactory;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.MessageInterpolator;
import jakarta.validation.ParameterNameProvider;
import jakarta.validation.TraversableResolver;
import jakarta.validation.UnexpectedTypeException;
import jakarta.validation.Valid;
import jakarta.validation.ValidationException;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.executable.ExecutableValidator;
import jakarta.validation.groups.Default;
import jakarta.validation.metadata.BeanDescriptor;
import jakarta.validation.metadata.ConstraintDescriptor;

final class MountainJakartaValidator implements jakarta.validation.Validator, ExecutableValidator {
    private static final String OBJECT_LABEL = "object";
    private static final ClassValue<List<DeclaredValidator>> DECLARED_VALIDATORS = new ClassValue<>() {
        @Override
        protected List<DeclaredValidator> computeValue(Class<?> type) {
            Constraint definition = type.getAnnotation(Constraint.class);
            if (definition == null) {
                return List.of();
            }
            return Arrays.stream(definition.validatedBy())
                    .map(candidate -> new DeclaredValidator(candidate,
                            ResolvableType.forClass(candidate).as(ConstraintValidator.class).getGeneric(1).resolve()))
                    .toList();
        }
    };

    private final MessageInterpolator interpolator;
    private final TraversableResolver resolver;
    private final ConstraintValidatorFactory constraintFactory;
    private final ParameterNameProvider parameterNames;
    private final ClockProvider clock;
    private final ClassValue<ConcurrentHashMap<Annotation, Validator>> preparedValidators = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<Annotation, Validator> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };
    private final ClassValue<ConcurrentHashMap<Executable, ExecutablePlan>> executablePlans = new ClassValue<>() {
        @Override
        protected ConcurrentHashMap<Executable, ExecutablePlan> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    MountainJakartaValidator(MessageInterpolator interpolator, TraversableResolver resolver,
            ConstraintValidatorFactory constraintFactory, ParameterNameProvider parameterNames, ClockProvider clock) {
        this.interpolator = interpolator;
        this.resolver = resolver;
        this.constraintFactory = constraintFactory;
        this.parameterNames = parameterNames;
        this.clock = clock;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Set<ConstraintViolation<T>> validate(T object, Class<?>... groups) {
        Objects.requireNonNull(object, OBJECT_LABEL);
        Set<ConstraintViolation<T>> result = new LinkedHashSet<>();
        validateBean(object, object, (Class<T>) object.getClass(), "", requestedGroups(groups), result,
                new IdentityHashMap<>());
        return Set.copyOf(result);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Set<ConstraintViolation<T>> validateProperty(T object, String propertyName, Class<?>... groups) {
        Objects.requireNonNull(object, OBJECT_LABEL);
        Objects.requireNonNull(propertyName, "propertyName");
        Set<ConstraintViolation<T>> result = new LinkedHashSet<>();
        Class<T> type = (Class<T>) object.getClass();
        boolean found = false;
        for (ConstraintProperties.Property property : ConstraintProperties.inspect(type)) {
            if (property.name().equals(propertyName)) {
                found = true;
                ValidationContext context = new ValidationContext();
                context.pushField(propertyName);
                Object value = ConstraintSupport.read(object, property, context);
                ValidationSite<T> site = new ValidationSite<>(object, type, object, value, propertyName,
                        requestedGroups(groups), result);
                validateAnnotations(site, property.accessor().getAnnotations());
                if (property.container().validating()) {
                    try {
                        property.container().validate(value, context);
                    } catch (ValidationsException exception) {
                        addViolation(site, exception);
                    }
                }
            }
        }
        if (!found && !propertyExists(type, propertyName)) {
            throw new IllegalArgumentException("Unknown constrained property: " + propertyName);
        }
        return Set.copyOf(result);
    }

    @Override
    public <T> Set<ConstraintViolation<T>> validateValue(Class<T> beanType, String propertyName, Object value,
            Class<?>... groups) {
        Objects.requireNonNull(beanType, "beanType");
        Objects.requireNonNull(propertyName, "propertyName");
        Set<ConstraintViolation<T>> result = new LinkedHashSet<>();
        boolean found = false;
        for (ConstraintProperties.Property property : ConstraintProperties.inspect(beanType)) {
            if (property.name().equals(propertyName)) {
                found = true;
                ValidationSite<T> site = new ValidationSite<>(null, beanType, null, value, propertyName,
                        requestedGroups(groups), result);
                validateAnnotations(site, property.accessor().getAnnotations());
                if (property.container().validating()) {
                    ValidationContext context = new ValidationContext();
                    context.pushField(propertyName);
                    try {
                        property.container().validate(value, context);
                    } catch (ValidationsException exception) {
                        addViolation(site, exception);
                    }
                }
            }
        }
        if (!found && !propertyExists(beanType, propertyName)) {
            throw new IllegalArgumentException("Unknown constrained property: " + propertyName);
        }
        return Set.copyOf(result);
    }

    @Override
    public BeanDescriptor getConstraintsForClass(Class<?> clazz) {
        return new MountainBeanDescriptor(Objects.requireNonNull(clazz));
    }

    @Override
    public <T> T unwrap(Class<T> type) {
        if (type.isInstance(this)) {
            return type.cast(this);
        }
        throw new ValidationException("Cannot unwrap Mountain Validator to " + type.getName());
    }

    @Override
    public ExecutableValidator forExecutables() {
        return this;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Set<ConstraintViolation<T>> validateParameters(T object, Method method, Object[] parameterValues,
            Class<?>... groups) {
        Objects.requireNonNull(object, OBJECT_LABEL);
        Objects.requireNonNull(method, "method");
        checkArguments(method.getParameterCount(), parameterValues);
        Set<ConstraintViolation<T>> result = new LinkedHashSet<>();
        Class<T> type = (Class<T>) object.getClass();
        String[] names = parameterNames.getParameterNames(method).toArray(String[]::new);
        List<ExecutableValuePlan> plans = executablePlan(method).parameters();
        for (int index = 0; index < parameterValues.length; index++) {
            String path = method.getName() + "." + names[index];
            ValidationSite<T> site = new ValidationSite<>(object, type, object, parameterValues[index], path,
                    requestedGroups(groups), result);
            validateExecutableValue(site, plans.get(index), method, index, parameterValues, null);
        }
        return Set.copyOf(result);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Set<ConstraintViolation<T>> validateReturnValue(T object, Method method, Object returnValue,
            Class<?>... groups) {
        Objects.requireNonNull(object, OBJECT_LABEL);
        Objects.requireNonNull(method, "method");
        Set<ConstraintViolation<T>> result = new LinkedHashSet<>();
        ValidationSite<T> site = new ValidationSite<>(object, (Class<T>) object.getClass(), object, returnValue,
                method.getName() + ".<return value>", requestedGroups(groups), result);
        validateExecutableValue(site, executablePlan(method).returnValue(), method, -1, null, returnValue);
        return Set.copyOf(result);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Set<ConstraintViolation<T>> validateConstructorParameters(Constructor<? extends T> constructor,
            Object[] parameterValues, Class<?>... groups) {
        Objects.requireNonNull(constructor, "constructor");
        checkArguments(constructor.getParameterCount(), parameterValues);
        Set<ConstraintViolation<T>> result = new LinkedHashSet<>();
        Class<T> type = (Class<T>) constructor.getDeclaringClass();
        String[] names = parameterNames.getParameterNames(constructor).toArray(String[]::new);
        List<ExecutableValuePlan> plans = executablePlan(constructor).parameters();
        for (int index = 0; index < parameterValues.length; index++) {
            String path = constructor.getDeclaringClass().getSimpleName() + "." + names[index];
            ValidationSite<T> site = new ValidationSite<>(null, type, null, parameterValues[index], path,
                    requestedGroups(groups), result);
            validateExecutableValue(site, plans.get(index), constructor, index, parameterValues, null);
        }
        return Set.copyOf(result);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Set<ConstraintViolation<T>> validateConstructorReturnValue(Constructor<? extends T> constructor,
            T createdObject, Class<?>... groups) {
        Objects.requireNonNull(constructor, "constructor");
        Set<ConstraintViolation<T>> result = new LinkedHashSet<>();
        ValidationSite<T> site = new ValidationSite<>(null, (Class<T>) constructor.getDeclaringClass(), null,
                createdObject, constructor.getDeclaringClass().getSimpleName() + ".<return value>",
                requestedGroups(groups), result);
        validateExecutableValue(site, executablePlan(constructor).returnValue(), constructor, -1, null, createdObject);
        return Set.copyOf(result);
    }

    private ExecutablePlan executablePlan(Executable executable) {
        return executablePlans.get(executable.getDeclaringClass()).computeIfAbsent(executable,
                MountainJakartaValidator::inspectExecutable);
    }

    private static ExecutablePlan inspectExecutable(Executable executable) {
        Parameter[] parameters = executable.getParameters();
        List<ExecutableValuePlan> plans = Arrays.stream(parameters)
                .map(parameter -> executableValuePlan(parameter.getAnnotations(), parameter.getAnnotatedType()))
                .toList();
        return new ExecutablePlan(plans,
                executableValuePlan(executable.getAnnotations(), executable.getAnnotatedReturnType()));
    }

    private static ExecutableValuePlan executableValuePlan(Annotation[] annotations, AnnotatedType type) {
        Set<Annotation> merged = new LinkedHashSet<>(Arrays.asList(annotations));
        merged.addAll(Arrays.asList(type.getAnnotations()));
        return new ExecutableValuePlan(List.copyOf(merged), ContainerPlan.compile(type, ConstraintSupport.plans()),
                merged.stream().anyMatch(annotation -> annotation.annotationType() == Valid.class));
    }

    private static Set<Class<?>> requestedGroups(Class<?>[] groups) {
        Objects.requireNonNull(groups, "groups");
        if (groups.length == 0) {
            return Set.of(Default.class);
        }
        for (Class<?> group : groups) {
            Objects.requireNonNull(group, "group");
        }
        return Set.copyOf(Arrays.asList(groups));
    }

    private static void checkArguments(int expected, Object[] values) {
        Objects.requireNonNull(values, "parameterValues");
        if (values.length != expected) {
            throw new IllegalArgumentException("Parameter count does not match executable declaration");
        }
    }

    private static boolean propertyExists(Class<?> type, String name) {
        if (BeanUtils.getPropertyDescriptor(type, name) != null) {
            return true;
        }
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            try {
                current.getDeclaredField(name);
                return true;
            } catch (NoSuchFieldException _) {
                // 继续检查类型层级。
            }
        }
        return false;
    }

    private <T> void validateExecutableValue(ValidationSite<T> site, ExecutableValuePlan plan, Executable executable,
            int parameterIndex, Object[] parameters, Object returnValue) {
        Set<ConstraintViolation<T>> violations = new LinkedHashSet<>();
        validateExecutableValue(new ValidationSite<>(site.root(), site.rootType(), site.leafBean(), site.value(),
                site.path(), site.groups(), violations), plan);
        for (ConstraintViolation<T> violation : violations) {
            site.result().add(
                    new MountainConstraintViolation<>(violation, executable, parameterIndex, parameters, returnValue));
        }
    }

    private <T> void validateExecutableValue(ValidationSite<T> site, ExecutableValuePlan plan) {
        validateAnnotations(site, plan.annotations());
        ContainerPlan container = plan.container();
        ValidationContext context = null;
        if (container.validating() || container.mayCascade()) {
            context = new ValidationContext();
            context.pushField(site.path());
        }
        if (container.validating()) {
            try {
                container.validate(site.value(), context);
            } catch (ValidationsException exception) {
                addViolation(site, exception);
            }
        }
        if (plan.cascading()) {
            validateBean(site.root(), site.value(), site.rootType(), site.path(), site.groups(), site.result(),
                    new IdentityHashMap<>());
        } else if (container.mayCascade()) {
            IdentityHashMap<Object, Boolean> elements = new IdentityHashMap<>();
            container.cascade(site.value(), context, (nested, nestedPath) -> {
                if (elements.put(nested, Boolean.TRUE) == null) {
                    validateBean(site.root(), nested, site.rootType(), nestedPath.canonicalFieldName(), site.groups(),
                            site.result(), new IdentityHashMap<>());
                }
            });
        }
    }

    private <T> void validateBean(T root, Object bean, Class<T> rootType, String prefix, Set<Class<?>> groups,
            Set<ConstraintViolation<T>> result, IdentityHashMap<Object, Boolean> visited) {
        if (bean == null || visited.put(bean, Boolean.TRUE) != null) {
            return;
        }
        try {
            validateBeanContents(root, bean, rootType, prefix, groups, result, visited);
        } finally {
            visited.remove(bean);
        }
    }

    private <T> void validateBeanContents(T root, Object bean, Class<T> rootType, String prefix, Set<Class<?>> groups,
            Set<ConstraintViolation<T>> result, IdentityHashMap<Object, Boolean> visited) {
        if (bean instanceof Optional<?> optional) {
            validateBean(root, optional.orElse(null), rootType, prefix, groups, result, visited);
        } else if (bean instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                validateBean(root, entry.getValue(), rootType, prefix + "[" + entry.getKey() + "]", groups, result,
                        visited);
            }
        } else if (bean instanceof Iterable<?> iterable) {
            int index = 0;
            for (Object item : iterable) {
                validateBean(root, item, rootType, prefix + "[" + index++ + "]", groups, result, visited);
            }
        } else if (bean.getClass().isArray()) {
            for (int index = 0; index < Array.getLength(bean); index++) {
                validateBean(root, Array.get(bean, index), rootType, prefix + "[" + index + "]", groups, result,
                        visited);
            }
        } else if (!bean.getClass().getName().startsWith("java.")) {
            ValidationSite<T> site = new ValidationSite<>(root, rootType, bean, bean, prefix, groups, result);
            validateAnnotations(site, bean.getClass().getAnnotations());
            validateBeanProperties(site, visited);
        }
    }

    private <T> void validateBeanProperties(ValidationSite<T> site, IdentityHashMap<Object, Boolean> visited) {
        MountainPath parentPath = new MountainPath(site.path());
        for (ConstraintProperties.Property property : ConstraintProperties.inspect(site.leafBean().getClass())) {
            String path = site.path().isEmpty() ? property.name() : site.path() + "." + property.name();
            if (resolver.isReachable(site.leafBean(), property.node(), site.rootType(), parentPath,
                    property.elementType())) {
                ValidationContext context = new ValidationContext();
                context.pushField(path);
                Object value = ConstraintSupport.read(site.leafBean(), property, context);
                ValidationSite<T> propertySite = new ValidationSite<>(site.root(), site.rootType(), site.leafBean(),
                        value, path, site.groups(), site.result());
                validateAnnotations(propertySite, property.accessor().getAnnotations());
                validateContainer(propertySite, property.container(), context);
                cascadeProperty(propertySite, property, property.node(), property.elementType(), parentPath, context,
                        visited);
            }
        }
    }

    private <T> void validateContainer(ValidationSite<T> site, ContainerPlan container, ValidationContext context) {
        if (container.validating()) {
            try {
                container.validate(site.value(), context);
            } catch (ValidationsException exception) {
                addViolation(site, exception);
            }
        }
    }

    private <T> void cascadeProperty(ValidationSite<T> site, ConstraintProperties.Property property,
            jakarta.validation.Path.Node node, ElementType elementType, jakarta.validation.Path parentPath,
            ValidationContext context, IdentityHashMap<Object, Boolean> visited) {
        if (!resolver.isCascadable(site.leafBean(), node, site.rootType(), parentPath, elementType)) {
            return;
        }
        if (property.cascading()) {
            validateBean(site.root(), site.value(), site.rootType(), site.path(), site.groups(), site.result(),
                    visited);
        } else if (property.container().mayCascade()) {
            IdentityHashMap<Object, Boolean> elements = new IdentityHashMap<>();
            property.container().cascade(site.value(), context, (nested, nestedPath) -> {
                if (elements.put(nested, Boolean.TRUE) == null) {
                    validateBean(site.root(), nested, site.rootType(), nestedPath.canonicalFieldName(), site.groups(),
                            site.result(), visited);
                }
            });
        }
    }

    private <T> void validateAnnotations(ValidationSite<T> site, Annotation[] annotations) {
        for (Annotation annotation : annotations) {
            validateAnnotation(site, annotation);
        }
    }

    private <T> void validateAnnotations(ValidationSite<T> site, List<Annotation> annotations) {
        for (Annotation annotation : annotations) {
            validateAnnotation(site, annotation);
        }
    }

    private <T> void validateAnnotation(ValidationSite<T> site, Annotation annotation) {
        for (Annotation constraint : ConstraintSupport.expand(annotation)) {
            validateConstraint(site, constraint);
        }
    }

    private <T> void validateConstraint(ValidationSite<T> site, Annotation constraint) {
        if (!constraint.annotationType().isAnnotationPresent(Constraint.class)) {
            return;
        }
        MountainConstraintDescriptor<?> descriptor = MountainConstraintDescriptor.of(constraint);
        if (descriptor.getGroups().stream()
                .noneMatch(group -> site.groups().stream().anyMatch(group::isAssignableFrom))) {
            return;
        }
        ValidationContext context = new ValidationContext();
        if (!site.path().isEmpty()) {
            context.pushField(site.path());
        }
        context.setAnnotation(constraint);
        try {
            Validator validator = validatorFor(constraint);
            if (validator != null) {
                Class<? extends Annotation> type = constraint.annotationType();
                Validator prepared = isTemporal(type) ? validator.prepare(constraint)
                        : preparedValidators.get(type).computeIfAbsent(constraint, validator::prepare);
                prepared.validate(site.value(), context);
            } else {
                if (!DECLARED_VALIDATORS.get(constraint.annotationType()).isEmpty()) {
                    validateDeclaredConstraint(site, constraint, descriptor);
                } else {
                    ConstraintSupport.plans().constraint(constraint).validate(site.value(), context);
                }
            }
        } catch (ValidationsException exception) {
            addViolation(site, exception, descriptor);
        }
    }

    private Validator validatorFor(Annotation annotation) {
        Class<? extends Annotation> type = annotation.annotationType();
        if (!DECLARED_VALIDATORS.get(type).isEmpty()) {
            // 显式声明的 Jakarta 校验器优先于内置校验器。
            return null;
        }
        if (type == Future.class) {
            return new FutureValidator(clock.getClock());
        }
        if (type == FutureOrPresent.class) {
            return new FutureOrPresentValidator(clock.getClock());
        }
        if (type == Past.class) {
            return new PastValidator(clock.getClock());
        }
        if (type == PastOrPresent.class) {
            return new PastOrPresentValidator(clock.getClock());
        }
        return ConstraintSupport.builtIn(type);
    }

    private static boolean isTemporal(Class<? extends Annotation> type) {
        return type == Future.class || type == FutureOrPresent.class || type == Past.class
                || type == PastOrPresent.class;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private <T> void validateDeclaredConstraint(ValidationSite<T> site, Annotation annotation,
            ConstraintDescriptor<?> descriptor) {
        Class<? extends ConstraintValidator<?, ?>> validatorType = DECLARED_VALIDATORS.get(annotation.annotationType())
                .stream()
                .filter(candidate -> site.value() == null || candidate.acceptedType() == null
                        || candidate.acceptedType().isAssignableFrom(site.value().getClass()))
                .map(DeclaredValidator::type).findFirst().orElseThrow(
                        () -> new UnexpectedTypeException("No validator for " + annotation.annotationType().getName()
                                + " and " + (site.value() == null ? "null" : site.value().getClass().getName())));
        ConstraintValidator instance = constraintFactory.getInstance(validatorType);
        try {
            instance.initialize(annotation);
            MountainConstraintValidatorContext context = new MountainConstraintValidatorContext(
                    descriptor.getMessageTemplate(), clock);
            if (!instance.isValid(site.value(), context)) {
                for (String template : context.getViolationMessageTemplates()) {
                    String message = interpolator.interpolate(template,
                            new InterpolationContext(descriptor, site.value()));
                    site.result().add(new MountainConstraintViolation<>(
                            new Location<>(site.root(), site.rootType(), site.leafBean(), site.path()),
                            new MountainConstraintViolation.Content(site.value(), message, template, descriptor)));
                }
            }
        } finally {
            constraintFactory.releaseInstance(instance);
        }
    }

    private <T> void addViolation(ValidationSite<T> site, ValidationsException exception) {
        Annotation annotation = exception instanceof ContextValidationsException contextual ? contextual.getAnnotation()
                : null;
        MountainConstraintDescriptor<?> descriptor = annotation == null ? null
                : MountainConstraintDescriptor.of(annotation);
        addViolation(site, exception, descriptor);
    }

    private <T> void addViolation(ValidationSite<T> site, ValidationsException exception,
            ConstraintDescriptor<?> descriptor) {
        String path = exception.getInvalidFieldName();
        if (path == null || path.isEmpty()) {
            path = site.path();
        }
        String template = descriptor == null ? exception.getInvalidMessage() : descriptor.getMessageTemplate();
        String message = descriptor == null ? exception.getInvalidMessage()
                : interpolator.interpolate(template, new InterpolationContext(descriptor, site.value()));
        site.result()
                .add(new MountainConstraintViolation<>(
                        new Location<>(site.root(), site.rootType(), site.leafBean(), path),
                        new MountainConstraintViolation.Content(site.value(), message, template, descriptor)));
    }

    private record ValidationSite<T>(T root, Class<T> rootType, Object leafBean, Object value, String path,
            Set<Class<?>> groups, Set<ConstraintViolation<T>> result) {
    }

    private record DeclaredValidator(Class<? extends ConstraintValidator<?, ?>> type, Class<?> acceptedType) {
    }

    private record ExecutableValuePlan(List<Annotation> annotations, ContainerPlan container, boolean cascading) {
    }

    private record ExecutablePlan(List<ExecutableValuePlan> parameters, ExecutableValuePlan returnValue) {
    }

    private record InterpolationContext(ConstraintDescriptor<?> descriptor, Object value)
            implements MessageInterpolator.Context {
        @Override
        public <T> T unwrap(Class<T> type) {
            if (type.isInstance(this)) {
                return type.cast(this);
            }
            throw new ValidationException("Cannot unwrap message context to " + type.getName());
        }

        @Override
        public ConstraintDescriptor<?> getConstraintDescriptor() {
            return descriptor;
        }

        @Override
        public Object getValidatedValue() {
            return value;
        }
    }
}
