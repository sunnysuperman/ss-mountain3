package com.sunnysuperman.mountain.validation;

import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.sunnysuperman.validation.api.exception.ValidationsException;

public class ValidationContext {
    private static final ClassValue<Method> MESSAGE_METHODS = new ClassValue<>() {
        @Override
        protected Method computeValue(Class<?> type) {
            try {
                return type.getMethod("message");
            } catch (NoSuchMethodException exception) {
                throw new ValidationsException("require message() of " + type.getName(), exception);
            }
        }
    };

    private Annotation annotation;
    private Object[] fields = new Object[4];
    private String[] elementLabels;
    private int depth;
    private Pattern pattern;
    private Matcher matcher;

    public void pushField(String fieldName) {
        ensureCapacity();
        fields[depth++] = fieldName;
    }

    public void popField() {
        if (depth == 0) {
            throw new NoSuchElementException();
        }
        fields[--depth] = null;
        if (elementLabels != null) {
            elementLabels[depth] = null;
        }
    }

    public String canonicalFieldName() {
        StringBuilder path = new StringBuilder();
        for (int index = 0; index < depth; index++) {
            String label = elementLabels == null ? null : elementLabels[index];
            if (label != null) {
                path.append('[').append(fields[index]).append(']').append(label);
            } else {
                if (!path.isEmpty()) {
                    path.append('.');
                }
                path.append(fields[index]);
            }
        }
        return path.toString();
    }

    public ValidationsException wrapValidationException(
            Function<ValidationContext, ValidationsException> messageProvider) {
        String message;
        try {
            message = (String) MESSAGE_METHODS.get(annotation.annotationType()).invoke(annotation);
        } catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException exception) {
            throw new ValidationsException("failed to call message() of " + annotation, exception);
        }
        if (!message.isEmpty() && message.charAt(0) != '{') {
            return new ContextValidationsException(this, message);
        }
        return messageProvider.apply(this);
    }

    public boolean matchesPattern(Pattern expression, CharSequence value) {
        if (pattern != expression) {
            pattern = expression;
            matcher = expression.matcher(value);
        } else {
            matcher.reset(value);
        }
        return matcher.matches();
    }

    public Annotation getAnnotation() {
        return annotation;
    }

    void pushElement(Object index, String label) {
        ensureCapacity();
        if (elementLabels == null) {
            elementLabels = new String[fields.length];
        }
        fields[depth] = index;
        elementLabels[depth++] = label;
    }

    void setAnnotation(Annotation annotation) {
        this.annotation = annotation;
    }

    private void ensureCapacity() {
        if (depth == fields.length) {
            fields = Arrays.copyOf(fields, depth * 2);
            if (elementLabels != null) {
                elementLabels = Arrays.copyOf(elementLabels, fields.length);
            }
        }
    }
}
