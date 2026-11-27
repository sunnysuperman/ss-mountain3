package com.sunnysuperman.mountain.validation;

import java.beans.PropertyDescriptor;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedArrayType;
import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.BeanUtils;

import com.sunnysuperman.validation.api.Validated;

import jakarta.validation.Valid;

/** 约束校验后执行 {@link Validated} 回调。 */
public final class ValidatedProcessor {
    private static final ClassValue<List<Child>> CHILDREN = new ClassValue<>() {
        @Override
        protected List<Child> computeValue(Class<?> type) {
            return inspect(type);
        }
    };

    private ValidatedProcessor() {
    }

    /**
     * 处理根对象及其 {@code @Valid} 对象图，先子对象后父对象。 调用方需先检查 Jakarta 约束违规。
     */
    public static void process(Object value) {
        if (value != null) {
            IdentityHashMap<Object, Boolean> active = new IdentityHashMap<>();
            IdentityHashMap<Object, Boolean> processed = new IdentityHashMap<>();
            if (value instanceof Optional<?> || value instanceof Map<?, ?> || value instanceof Iterable<?>
                    || value.getClass().isArray()) {
                processValue(value, null, true, active, processed);
            } else {
                processBean(value, active, processed);
            }
        }
    }

    private static List<Child> inspect(Class<?> type) {
        List<Child> children = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()
                        && cascading(field.getAnnotations(), field.getAnnotatedType())) {
                    field.trySetAccessible();
                    children.add(new Child(field, null, field.getAnnotatedType(), directValid(field.getAnnotations())));
                }
            }
        }
        if (!type.isRecord()) {
            for (PropertyDescriptor property : BeanUtils.getPropertyDescriptors(type)) {
                Method getter = property.getReadMethod();
                if (getter != null && cascading(getter.getAnnotations(), getter.getAnnotatedReturnType())) {
                    getter.trySetAccessible();
                    children.add(new Child(null, getter, getter.getAnnotatedReturnType(),
                            directValid(getter.getAnnotations())));
                }
            }
        }
        return List.copyOf(children);
    }

    private static boolean cascading(Annotation[] annotations, AnnotatedType type) {
        if (directValid(annotations) || directValid(type.getAnnotations())) {
            return true;
        }
        if (type instanceof AnnotatedParameterizedType parameterized) {
            for (AnnotatedType argument : parameterized.getAnnotatedActualTypeArguments()) {
                if (cascading(new Annotation[0], argument)) {
                    return true;
                }
            }
        }
        return type instanceof AnnotatedArrayType array
                && cascading(new Annotation[0], array.getAnnotatedGenericComponentType());
    }

    private static boolean directValid(Annotation[] annotations) {
        for (Annotation annotation : annotations) {
            if (annotation.annotationType() == Valid.class) {
                return true;
            }
        }
        return false;
    }

    private static void processBean(Object value, IdentityHashMap<Object, Boolean> active,
            IdentityHashMap<Object, Boolean> processed) {
        if (value == null || value.getClass().getName().startsWith("java.") || processed.containsKey(value)
                || active.put(value, Boolean.TRUE) != null) {
            return;
        }
        try {
            for (Child child : CHILDREN.get(value.getClass())) {
                processValue(child.read(value), child.type(),
                        child.cascading() || directValid(child.type().getAnnotations()), active, processed);
            }
            if (value instanceof Validated validated) {
                validated.validate();
            }
            processed.put(value, Boolean.TRUE);
        } finally {
            active.remove(value);
        }
    }

    private static void processValue(Object value, AnnotatedType type, boolean cascading,
            IdentityHashMap<Object, Boolean> active, IdentityHashMap<Object, Boolean> processed) {
        if (value == null || active.containsKey(value)) {
            return;
        }
        if (value instanceof Optional<?> || value instanceof Map<?, ?> || value instanceof Iterable<?>
                || value.getClass().isArray()) {
            active.put(value, Boolean.TRUE);
            try {
                switch (value) {
                case Optional<?> optional -> {
                    AnnotatedType elementType = argument(type, 0);
                    processValue(optional.orElse(null), elementType, cascading || directValid(annotations(elementType)),
                            active, processed);
                }
                case Map<?, ?> map -> processMap(map, type, cascading, active, processed);
                case Iterable<?> iterable -> processIterable(iterable, argument(type, 0), cascading, active, processed);
                default -> processArray(value, type, cascading, active, processed);
                }
            } finally {
                active.remove(value);
            }
        } else if (cascading && !value.getClass().getName().startsWith("java.")) {
            processBean(value, active, processed);
        }
    }

    private static void processMap(Map<?, ?> map, AnnotatedType type, boolean cascading,
            IdentityHashMap<Object, Boolean> active, IdentityHashMap<Object, Boolean> processed) {
        AnnotatedType keyType = argument(type, 0);
        AnnotatedType valueType = argument(type, 1);
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (keyType != null && cascading(new Annotation[0], keyType)) {
                processValue(entry.getKey(), keyType, directValid(keyType.getAnnotations()), active, processed);
            }
            processValue(entry.getValue(), valueType, cascading || directValid(annotations(valueType)), active,
                    processed);
        }
    }

    private static void processIterable(Iterable<?> iterable, AnnotatedType elementType, boolean cascading,
            IdentityHashMap<Object, Boolean> active, IdentityHashMap<Object, Boolean> processed) {
        boolean elementCascade = cascading || directValid(annotations(elementType));
        for (Object item : iterable) {
            processValue(item, elementType, elementCascade, active, processed);
        }
    }

    private static void processArray(Object array, AnnotatedType type, boolean cascading,
            IdentityHashMap<Object, Boolean> active, IdentityHashMap<Object, Boolean> processed) {
        AnnotatedType elementType = type instanceof AnnotatedArrayType annotated
                ? annotated.getAnnotatedGenericComponentType()
                : null;
        boolean elementCascade = cascading || directValid(annotations(elementType));
        for (int index = 0; index < Array.getLength(array); index++) {
            processValue(Array.get(array, index), elementType, elementCascade, active, processed);
        }
    }

    private static AnnotatedType argument(AnnotatedType type, int index) {
        if (type instanceof AnnotatedParameterizedType parameterized) {
            AnnotatedType[] arguments = parameterized.getAnnotatedActualTypeArguments();
            return index < arguments.length ? arguments[index] : null;
        }
        return null;
    }

    private static Annotation[] annotations(AnnotatedType type) {
        return type == null ? new Annotation[0] : type.getAnnotations();
    }

    private record Child(Field field, Method getter, AnnotatedType type, boolean cascading) {
        Object read(Object bean) {
            try {
                return field == null ? getter.invoke(bean) : field.get(bean);
            } catch (ReflectiveOperationException exception) {
                String name = field == null ? getter.getName() : field.getName();
                throw new IllegalStateException("Cannot read cascading property " + name, exception);
            }
        }
    }
}
