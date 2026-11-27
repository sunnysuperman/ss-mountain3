package com.sunnysuperman.mountain.validation;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.reflect.AccessibleObject;
import java.lang.reflect.AnnotatedArrayType;
import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.BeanUtils;

import jakarta.validation.Path;

final class ConstraintProperties {
    private static final ClassValue<List<Property>> PROPERTIES = new ClassValue<>() {
        @Override
        protected List<Property> computeValue(Class<?> type) {
            return inspectUncached(type, ConstraintSupport.plans());
        }
    };

    private ConstraintProperties() {
    }

    static List<Property> inspect(Class<?> type) {
        return PROPERTIES.get(Objects.requireNonNull(type, "type"));
    }

    private static List<Property> inspectUncached(Class<?> type, ValidationPlans plans) {
        List<Property> properties = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                addField(properties, field, plans);
            }
        }
        if (type.isRecord()) {
            return List.copyOf(properties);
        }
        for (var property : BeanUtils.getPropertyDescriptors(type)) {
            var getter = property.getReadMethod();
            if (getter != null) {
                if (getter.getAnnotations().length == 0 && properties.stream()
                        .anyMatch(existing -> existing.name().equals(property.getName())
                                && existing.accessor() instanceof Field field
                                && sameContainerAnnotations(field, getter))) {
                    continue;
                }
                add(properties, property.getName(), getter.getAnnotatedReturnType(), getter.getAnnotations(), getter,
                        plans);
            }
        }
        return List.copyOf(properties);
    }

    private static boolean sameContainerAnnotations(Field field, Method getter) {
        AnnotatedType source = field.getAnnotatedType();
        AnnotatedType target = getter.getAnnotatedReturnType();
        if (!source.getType().equals(target.getType())
                || !Arrays.asList(source.getAnnotations()).containsAll(Arrays.asList(target.getAnnotations()))) {
            return false;
        }
        if (source instanceof AnnotatedParameterizedType parameterized
                && target instanceof AnnotatedParameterizedType returned) {
            return Arrays.toString(parameterized.getAnnotatedActualTypeArguments())
                    .equals(Arrays.toString(returned.getAnnotatedActualTypeArguments()));
        }
        if (source instanceof AnnotatedArrayType array && target instanceof AnnotatedArrayType returned) {
            return array.getAnnotatedGenericComponentType().toString()
                    .equals(returned.getAnnotatedGenericComponentType().toString());
        }
        return true;
    }

    private static void addField(List<Property> properties, Field field, ValidationPlans plans) {
        if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
            add(properties, field.getName(), field.getAnnotatedType(), field.getAnnotations(), field, plans);
        }
    }

    private static void add(List<Property> properties, String name, AnnotatedType type, Annotation[] annotations,
            AccessibleObject accessor, ValidationPlans plans) {
        Set<Annotation> merged = new LinkedHashSet<>(Arrays.asList(annotations));
        merged.addAll(Arrays.asList(type.getAnnotations()));
        List<Annotation> constraints = merged.stream()
                .filter(annotation -> !ConstraintSupport.expand(annotation).isEmpty()).toList();
        boolean cascading = merged.stream()
                .anyMatch(annotation -> annotation.annotationType() == jakarta.validation.Valid.class);
        if (!(accessor instanceof Field) && constraints.isEmpty() && !cascading
                && !ConstraintSupport.relevantContainer(type)) {
            return;
        }
        ContainerPlan container = ContainerPlan.compile(type, plans);
        if (!constraints.isEmpty() || cascading || container.validating() || container.mayCascade()) {
            accessor.trySetAccessible();
            ElementType elementType = accessor instanceof Field ? ElementType.FIELD : ElementType.METHOD;
            properties.add(new Property(name, cascading, container, accessor, new MountainPath(name).iterator().next(),
                    elementType));
        }
    }

    record Property(String name, boolean cascading, ContainerPlan container, AccessibleObject accessor, Path.Node node,
            ElementType elementType) {
    }
}
