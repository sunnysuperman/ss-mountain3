package com.sunnysuperman.mountain.lang.utils;

import java.lang.annotation.Annotation;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;

public final class Types {
    private Types() {
    }

    @SuppressWarnings("unchecked")
    public static <T> T newInstance(Class<?> type) {
        try {
            return (T) type.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new UnexpectedException(e);
        }
    }

    public static ParameterizedType findParameterizedType(Class<?> clazz, Class<?> parameterizedClass) {
        while (true) {
            Type superType = clazz.getGenericSuperclass();
            if (superType == null || superType == Object.class) {
                return null;
            }
            if (superType instanceof ParameterizedType ptype) {

                if (ptype.getRawType() == parameterizedClass) {
                    return ptype;
                }
                clazz = (Class<?>) ptype.getRawType();
            } else {
                clazz = (Class<?>) superType;
            }
        }
    }

    public static boolean isByteArray(Class<?> type) {
        return type.isArray() && type.getComponentType().equals(byte.class);
    }

    public static Set<Class<?>> findTypesAnnotatedWith(String[] packages, boolean inherited, Class<?>... annotations) {
        validatePackages(packages);
        Set<Class<?>> classes = new HashSet<>();
        try (ScanResult scan = scanner(packages).enableAnnotationInfo().scan()) {
            for (Class<?> type : annotations) {
                Class<? extends Annotation> annotation = type.asSubclass(Annotation.class);
                scan.getClassesWithAnnotation(annotation.getName()).stream().map(Types::loadClass)
                        .filter(candidate -> inherited || candidate.getDeclaredAnnotation(annotation) != null)
                        .forEach(classes::add);
            }
        }
        return classes;
    }

    public static Set<Class<?>> findTypesAnnotatedWith(String[] packages, Class<?>... annotations) {
        return findTypesAnnotatedWith(packages, true, annotations);
    }

    public static Set<Class<?>> findSubTypesOf(String[] packages, Class<?> type) {
        validatePackages(packages);
        try (ScanResult scan = scanner(packages).scan()) {
            return (type.isInterface() ? scan.getAllClassesImplementing(type.getName())
                    : scan.getAllSubclasses(type.getName())).stream().map(Types::loadClass).collect(Collectors.toSet());
        }
    }

    private static Class<?> loadClass(ClassInfo info) {
        ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
        ClassLoader loader = contextLoader != null ? contextLoader : Types.class.getClassLoader();
        try {
            return Class.forName(info.getName(), false, loader);
        } catch (ClassNotFoundException e) {
            throw new UnexpectedException(e);
        }
    }

    private static ClassGraph scanner(String[] packages) {
        return new ClassGraph().enableClasspath().enableNonSystemModules().acceptPackages(packages).enableClassInfo()
                .ignoreClassVisibility();
    }

    private static void validatePackages(String[] packages) {
        if (packages == null || packages.length == 0) {
            throw new IllegalArgumentException("Require packages");
        }
    }
}
