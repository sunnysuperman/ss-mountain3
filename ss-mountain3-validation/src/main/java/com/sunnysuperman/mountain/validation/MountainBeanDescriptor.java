package com.sunnysuperman.mountain.validation;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import jakarta.validation.metadata.BeanDescriptor;
import jakarta.validation.metadata.ConstraintDescriptor;
import jakarta.validation.metadata.ConstructorDescriptor;
import jakarta.validation.metadata.ElementDescriptor;
import jakarta.validation.metadata.GroupConversionDescriptor;
import jakarta.validation.metadata.MethodDescriptor;
import jakarta.validation.metadata.MethodType;
import jakarta.validation.metadata.PropertyDescriptor;
import jakarta.validation.metadata.Scope;

final class MountainBeanDescriptor implements BeanDescriptor {
    private final Class<?> type;
    private final Set<ConstraintDescriptor<?>> constraints;
    private final Map<String, PropertyDescriptor> properties;

    MountainBeanDescriptor(Class<?> type) {
        this.type = type;
        constraints = descriptors(type.getAnnotations());
        Map<String, PropertyDescriptor> found = new LinkedHashMap<>();
        for (ConstraintProperties.Property property : ConstraintProperties.inspect(type)) {
            found.putIfAbsent(property.name(), new Property(property));
        }
        properties = Map.copyOf(found);
    }

    @Override
    public boolean hasConstraints() {
        return !constraints.isEmpty();
    }

    @Override
    public ElementDescriptor.ConstraintFinder findConstraints() {
        return new Finder(constraints);
    }

    @Override
    public PropertyDescriptor getConstraintsForProperty(String name) {
        return properties.get(name);
    }

    @Override
    public MethodDescriptor getConstraintsForMethod(String name, Class<?>... parameterTypes) {
        return null;
    }

    @Override
    public Set<MethodDescriptor> getConstrainedMethods(MethodType methodType, MethodType... methodTypes) {
        return Set.of();
    }

    @Override
    public ConstructorDescriptor getConstraintsForConstructor(Class<?>... parameterTypes) {
        return null;
    }

    @Override
    public boolean isBeanConstrained() {
        return !constraints.isEmpty() || !properties.isEmpty();
    }

    @Override
    public Set<PropertyDescriptor> getConstrainedProperties() {
        return Set.copyOf(properties.values());
    }

    @Override
    public Set<ConstructorDescriptor> getConstrainedConstructors() {
        return Set.of();
    }

    @Override
    public Class<?> getElementClass() {
        return type;
    }

    @Override
    public Set<ConstraintDescriptor<?>> getConstraintDescriptors() {
        return constraints;
    }

    private static Set<ConstraintDescriptor<?>> descriptors(Annotation[] annotations) {
        Set<ConstraintDescriptor<?>> result = new LinkedHashSet<>();
        for (Annotation annotation : annotations) {
            for (Annotation constraint : ConstraintSupport.expand(annotation)) {
                if (constraint.annotationType().isAnnotationPresent(jakarta.validation.Constraint.class)) {
                    result.add(MountainConstraintDescriptor.of(constraint));
                }
            }
        }
        return Set.copyOf(result);
    }

    private static final class Property implements PropertyDescriptor {
        private final String name;
        private final Class<?> type;
        private final Set<ConstraintDescriptor<?>> constraints;
        private final boolean cascading;

        private Property(ConstraintProperties.Property property) {
            name = property.name();
            type = property.accessor() instanceof Field field ? field.getType()
                    : ((Method) property.accessor()).getReturnType();
            constraints = descriptors(property.accessor().getAnnotations());
            cascading = property.cascading();
        }

        @Override
        public boolean hasConstraints() {
            return !constraints.isEmpty();
        }

        @Override
        public ElementDescriptor.ConstraintFinder findConstraints() {
            return new Finder(constraints);
        }

        @Override
        public boolean isCascaded() {
            return cascading;
        }

        @Override
        public String getPropertyName() {
            return name;
        }

        @Override
        public Set<GroupConversionDescriptor> getGroupConversions() {
            return Set.of();
        }

        @Override
        public Set<jakarta.validation.metadata.ContainerElementTypeDescriptor> getConstrainedContainerElementTypes() {
            return Set.of();
        }

        @Override
        public Class<?> getElementClass() {
            return type;
        }

        @Override
        public Set<ConstraintDescriptor<?>> getConstraintDescriptors() {
            return constraints;
        }
    }

    private static final class Finder implements ElementDescriptor.ConstraintFinder {
        private Set<ConstraintDescriptor<?>> constraints;

        private Finder(Set<ConstraintDescriptor<?>> constraints) {
            this.constraints = constraints;
        }

        @Override
        public ElementDescriptor.ConstraintFinder unorderedAndMatchingGroups(Class<?>... groups) {
            Set<Class<?>> requested = Set.copyOf(Arrays.asList(groups));
            constraints = constraints.stream()
                    .filter(descriptor -> descriptor.getGroups().stream().anyMatch(requested::contains))
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            return this;
        }

        @Override
        public ElementDescriptor.ConstraintFinder lookingAt(Scope scope) {
            return this;
        }

        @Override
        public ElementDescriptor.ConstraintFinder declaredOn(ElementType... types) {
            return this;
        }

        @Override
        public boolean hasConstraints() {
            return !constraints.isEmpty();
        }

        @Override
        public Set<ConstraintDescriptor<?>> getConstraintDescriptors() {
            return constraints;
        }
    }
}
