package com.sunnysuperman.mountain.validation;

import java.beans.PropertyDescriptor;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.Set;

import org.springframework.beans.BeanUtils;

import com.sunnysuperman.validation.api.Conversion;
import com.sunnysuperman.validation.api.Converter;
import com.sunnysuperman.validation.api.exception.ValidationsException;

import jakarta.validation.Valid;

/** 在 Jakarta Validation 校验前转换带注解的输入。 */
public final class ConversionProcessor {
    private static final Map<Class<? extends Annotation>, Converter<?, ?>> CONVERTERS = loadConverters();
    private static final ClassValue<BeanPlan> BEANS = new ClassValue<>() {
        @Override
        protected BeanPlan computeValue(Class<?> type) {
            return inspectBean(type);
        }
    };
    private static final ClassValue<RecordPlan> RECORDS = new ClassValue<>() {
        @Override
        protected RecordPlan computeValue(Class<?> type) {
            return inspectRecord(type);
        }
    };

    private ConversionProcessor() {
    }

    @SuppressWarnings("unchecked")
    public static <T> T process(T value) {
        return (T) normalizeValue(value, new IdentityHashMap<>());
    }

    public static Object processParameter(Object value, Annotation[] annotations) {
        ConversionRule rule = conversion(annotations);
        if (rule != null && rule.supports(value, null)) {
            return rule.apply(value);
        }
        return process(value);
    }

    static boolean hasConversion(Annotation[] annotations) {
        for (Annotation annotation : annotations) {
            if (annotation.annotationType().isAnnotationPresent(Conversion.class)) {
                return true;
            }
        }
        return false;
    }

    private static Object normalizeValue(Object value, IdentityHashMap<Object, Object> visited) {
        return normalizeValue(value, visited, null);
    }

    private static Object normalizeValue(Object value, IdentityHashMap<Object, Object> visited,
            ConversionRule forcedConversion) {
        if (value == null || value instanceof String || value.getClass().isPrimitive() || value.getClass().isEnum()
                || value.getClass().getName().startsWith("java.time.")) {
            return value;
        }
        if (visited.containsKey(value)) {
            return visited.get(value);
        }
        visited.put(value, value);
        Object result;
        if (value instanceof Optional<?> optional) {
            result = optional.map(item -> normalizeValue(item, visited));
        } else if (value instanceof Map<?, ?> map) {
            result = normalizeMap(map, visited);
        } else if (value instanceof Collection<?> collection) {
            result = normalizeCollection(collection, visited);
        } else if (value.getClass().isArray()) {
            result = normalizeArray(value, visited);
        } else if (value.getClass().getName().startsWith("java.")) {
            result = value;
        } else if (value.getClass().isRecord()) {
            result = normalizeRecord(value, visited, forcedConversion);
        } else {
            result = normalizeBean(value, visited, forcedConversion);
        }
        visited.put(value, result);
        return result;
    }

    private static Object normalizeMap(Map<?, ?> map, IdentityHashMap<Object, Object> visited) {
        Map<Object, Object> converted = LinkedHashMap.newLinkedHashMap(map.size());
        boolean changed = false;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            Object item = normalizeValue(entry.getValue(), visited);
            converted.put(entry.getKey(), item);
            changed |= item != entry.getValue();
        }
        return changed ? converted : map;
    }

    private static Object normalizeCollection(Collection<?> collection, IdentityHashMap<Object, Object> visited) {
        List<Object> converted = new ArrayList<>(collection.size());
        boolean changed = false;
        for (Object item : collection) {
            Object normalized = normalizeValue(item, visited);
            converted.add(normalized);
            changed |= normalized != item;
        }
        if (!changed) {
            return collection;
        }
        return collection instanceof Set<?> ? new LinkedHashSet<>(converted) : converted;
    }

    private static Object normalizeArray(Object array, IdentityHashMap<Object, Object> visited) {
        int length = Array.getLength(array);
        Object copy = Array.newInstance(array.getClass().getComponentType(), length);
        boolean changed = false;
        for (int index = 0; index < length; index++) {
            Object original = Array.get(array, index);
            Object normalized = normalizeValue(original, visited);
            Array.set(copy, index, normalized);
            changed |= normalized != original;
        }
        return changed ? copy : array;
    }

    private static Object normalizeRecord(Object recordValue, IdentityHashMap<Object, Object> visited,
            ConversionRule forcedConversion) {
        RecordPlan plan = RECORDS.get(recordValue.getClass());
        Object[] values = new Object[plan.components().size()];
        ConversionRule defaultConversion = forcedConversion == null ? plan.defaultConversion() : forcedConversion;
        boolean changed = false;
        try {
            for (int index = 0; index < values.length; index++) {
                RecordPart component = plan.components().get(index);
                Object original = component.accessor().invoke(recordValue);
                Object normalized = normalizeProperty(original, component.property(), defaultConversion, visited);
                values[index] = normalized;
                changed |= normalized != original;
            }
            if (!changed) {
                return recordValue;
            }
            return plan.constructor().newInstance(values);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot normalize record " + recordValue.getClass().getName(), exception);
        }
    }

    private static Object normalizeBean(Object bean, IdentityHashMap<Object, Object> visited,
            ConversionRule forcedConversion) {
        BeanPlan plan = BEANS.get(bean.getClass());
        ConversionRule defaultConversion = forcedConversion == null ? plan.defaultConversion() : forcedConversion;
        for (BeanPart field : plan.fields()) {
            if (field.property().conversion() != null || field.property().cascading() || defaultConversion != null) {
                normalizeField(bean, field, defaultConversion, visited);
            }
        }
        return bean;
    }

    private static void normalizeField(Object bean, BeanPart part, ConversionRule defaultConversion,
            IdentityHashMap<Object, Object> visited) {
        Field field = part.field();
        try {
            Object original = field.get(bean);
            Object normalized = normalizeProperty(original, part.property(), defaultConversion, visited);
            if (normalized != original) {
                if (Modifier.isFinal(field.getModifiers()) || part.setter() == null) {
                    throw new ValidationsException("A public setter is required for: " + field.getName());
                }
                part.setter().invoke(bean, normalized);
            }
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(
                    "Cannot normalize " + field.getDeclaringClass().getName() + "." + field.getName(), exception);
        }
    }

    private static BeanPlan inspectBean(Class<?> type) {
        ConversionRule defaultConversion = conversion(type.getAnnotations());
        List<BeanPart> fields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) {
                    continue;
                }
                field.trySetAccessible();
                PropertyDescriptor descriptor = BeanUtils.getPropertyDescriptor(type, field.getName());
                Method setter = descriptor == null ? null : descriptor.getWriteMethod();
                if (setter != null) {
                    setter.trySetAccessible();
                }
                fields.add(new BeanPart(field, setter,
                        property(fieldAnnotations(field, descriptor), field.getAnnotatedType())));
            }
        }
        return new BeanPlan(defaultConversion, List.copyOf(fields));
    }

    private static RecordPlan inspectRecord(Class<?> type) {
        RecordComponent[] components = type.getRecordComponents();
        Class<?>[] types = new Class<?>[components.length];
        List<RecordPart> parts = new ArrayList<>(components.length);
        try {
            for (int index = 0; index < components.length; index++) {
                RecordComponent component = components[index];
                types[index] = component.getType();
                Method accessor = component.getAccessor();
                accessor.trySetAccessible();
                Field field = type.getDeclaredField(component.getName());
                parts.add(new RecordPart(accessor, property(field.getAnnotations(), field.getAnnotatedType())));
            }
            Constructor<?> constructor = type.getDeclaredConstructor(types);
            constructor.trySetAccessible();
            return new RecordPlan(conversion(type.getAnnotations()), List.copyOf(parts), constructor);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot inspect record " + type.getName(), exception);
        }
    }

    private static PropertyPlan property(Annotation[] annotations, AnnotatedType type) {
        return new PropertyPlan(conversion(annotations), type, cascading(annotations, type));
    }

    private static Annotation[] fieldAnnotations(Field field, PropertyDescriptor property) {
        Annotation[] annotations = field.getAnnotations();
        if (property == null || property.getReadMethod() == null) {
            return annotations;
        }
        Annotation[] getterAnnotations = property.getReadMethod().getAnnotations();
        Annotation[] combined = Arrays.copyOf(annotations, annotations.length + getterAnnotations.length);
        System.arraycopy(getterAnnotations, 0, combined, annotations.length, getterAnnotations.length);
        return combined;
    }

    private static Object normalizeProperty(Object value, PropertyPlan property, ConversionRule defaultConversion,
            IdentityHashMap<Object, Object> visited) {
        ConversionRule selected = property.conversion();
        Type type = property.type().getType();
        if (selected != null && selected.supports(value, type)) {
            return selected.apply(value);
        }
        if (value instanceof String || value == null && type == String.class) {
            return defaultConversion != null && defaultConversion.supports(value, type) ? defaultConversion.apply(value)
                    : value;
        }
        if (selected != null && selected.valueType() == String.class && isBeanValue(value)) {
            return normalizeValue(value, visited, selected);
        }
        return property.cascading() ? normalizeValue(value, visited) : value;
    }

    private static boolean isBeanValue(Object value) {
        return value != null && !(value instanceof Collection<?> || value instanceof Map<?, ?>)
                && !value.getClass().isArray();
    }

    private static boolean cascading(Annotation[] annotations, AnnotatedType type) {
        for (Annotation annotation : annotations) {
            if (annotation.annotationType() == Valid.class) {
                return true;
            }
        }
        for (Annotation annotation : type.getAnnotations()) {
            if (annotation.annotationType() == Valid.class) {
                return true;
            }
        }
        if (type instanceof AnnotatedParameterizedType parameterized) {
            for (AnnotatedType argument : parameterized.getAnnotatedActualTypeArguments()) {
                if (cascading(new Annotation[0], argument)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static ConversionRule conversion(Annotation[] annotations) {
        for (Annotation annotation : annotations) {
            Class<? extends Annotation> type = annotation.annotationType();
            if (type.isAnnotationPresent(Conversion.class)) {
                Converter<?, ?> converter = CONVERTERS.get(type);
                if (converter == null) {
                    throw new IllegalStateException("No Converter registered for @" + type.getName());
                }
                return new ConversionRule(annotation, converter);
            }
        }
        return null;
    }

    private static Map<Class<? extends Annotation>, Converter<?, ?>> loadConverters() {
        Map<Class<? extends Annotation>, Converter<?, ?>> converters = new HashMap<>();
        for (Converter<?, ?> converter : ServiceLoader.load(Converter.class)) {
            Class<? extends Annotation> type = converter.annotationType();
            if (type == null || !type.isAnnotationPresent(Conversion.class)) {
                throw new IllegalStateException(
                        "Converter must declare an annotation marked @Conversion: " + converter.getClass().getName());
            }
            Converter<?, ?> previous = converters.putIfAbsent(type, converter);
            if (previous != null) {
                throw new IllegalStateException("Multiple Converters registered for @" + type.getName() + ": "
                        + previous.getClass().getName() + ", " + converter.getClass().getName());
            }
        }
        return Map.copyOf(converters);
    }

    private record PropertyPlan(ConversionRule conversion, AnnotatedType type, boolean cascading) {
    }

    private record BeanPart(Field field, Method setter, PropertyPlan property) {
    }

    private record BeanPlan(ConversionRule defaultConversion, List<BeanPart> fields) {
    }

    private record RecordPart(Method accessor, PropertyPlan property) {
    }

    private record RecordPlan(ConversionRule defaultConversion, List<RecordPart> components,
            Constructor<?> constructor) {
    }

    private static final class ConversionRule {
        private final Annotation annotation;
        private final Converter<?, ?> converter;

        private ConversionRule(Annotation annotation, Converter<?, ?> converter) {
            this.annotation = annotation;
            this.converter = converter;
        }

        private Class<?> valueType() {
            return converter.valueType();
        }

        private boolean supports(Object value, Type declaredType) {
            Class<?> supportedType = valueType();
            return value == null
                    ? declaredType == null
                            || declaredType instanceof Class<?> type && supportedType.isAssignableFrom(type)
                    : supportedType.isInstance(value);
        }

        @SuppressWarnings({ "rawtypes", "unchecked" })
        private Object apply(Object value) {
            return ((Converter) converter).convert(value, annotation);
        }
    }
}
