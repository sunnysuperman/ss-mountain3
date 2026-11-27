package com.sunnysuperman.mountain.validation;

import java.lang.reflect.Executable;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import jakarta.validation.ValidationException;
import jakarta.validation.metadata.ConstraintDescriptor;

final class MountainConstraintViolation<T> implements ConstraintViolation<T> {
    private final T rootBean;
    private final Class<T> rootClass;
    private final Object leafBean;
    private final Object invalidValue;
    private final String message;
    private final String messageTemplate;
    private final Path path;
    private final ConstraintDescriptor<?> descriptor;
    private final Object[] executableParameters;
    private final Object executableReturnValue;

    MountainConstraintViolation(Location<T> location, Content content) {
        rootBean = location.rootBean();
        rootClass = location.rootClass();
        leafBean = location.leafBean();
        invalidValue = content.invalidValue();
        message = content.message();
        messageTemplate = content.messageTemplate();
        path = new MountainPath(location.path());
        descriptor = content.descriptor();
        executableParameters = null;
        executableReturnValue = null;
    }

    MountainConstraintViolation(ConstraintViolation<T> violation, Executable executable, int parameterIndex,
            Object[] parameters, Object returnValue) {
        rootBean = violation.getRootBean();
        rootClass = violation.getRootBeanClass();
        leafBean = violation.getLeafBean();
        invalidValue = violation.getInvalidValue();
        message = violation.getMessage();
        messageTemplate = violation.getMessageTemplate();
        path = new MountainPath(violation.getPropertyPath().toString(), executable, parameterIndex);
        descriptor = violation.getConstraintDescriptor();
        executableParameters = parameters;
        executableReturnValue = returnValue;
    }

    @Override
    public <U> U unwrap(Class<U> type) {
        if (type.isInstance(this)) {
            return type.cast(this);
        }
        throw new ValidationException("Cannot unwrap constraint violation to " + type.getName());
    }

    @Override
    public String getMessage() {
        return message;
    }

    @Override
    public String getMessageTemplate() {
        return messageTemplate;
    }

    @Override
    public T getRootBean() {
        return rootBean;
    }

    @Override
    public Class<T> getRootBeanClass() {
        return rootClass;
    }

    @Override
    public Object getLeafBean() {
        return leafBean;
    }

    @Override
    @SuppressWarnings("java:S1168") // Jakarta Validation 规定 Bean 或属性违规时返回 null。
    public Object[] getExecutableParameters() {
        return executableParameters;
    }

    @Override
    public Object getExecutableReturnValue() {
        return executableReturnValue;
    }

    @Override
    public Path getPropertyPath() {
        return path;
    }

    @Override
    public Object getInvalidValue() {
        return invalidValue;
    }

    @Override
    public ConstraintDescriptor<?> getConstraintDescriptor() {
        return descriptor;
    }

    record Location<T>(T rootBean, Class<T> rootClass, Object leafBean, String path) {
    }

    record Content(Object invalidValue, String message, String messageTemplate, ConstraintDescriptor<?> descriptor) {
    }
}
