package com.sunnysuperman.mountain.validation;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.ClockProvider;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.ValidationException;

final class MountainConstraintValidatorContext implements ConstraintValidatorContext {
    private final String defaultTemplate;
    private final ClockProvider clock;

    private final List<String> customTemplates = new ArrayList<>();
    private boolean defaultDisabled;

    MountainConstraintValidatorContext(String defaultTemplate, ClockProvider clock) {
        this.defaultTemplate = defaultTemplate;
        this.clock = clock;
    }

    @Override
    public void disableDefaultConstraintViolation() {
        defaultDisabled = true;
    }

    @Override
    public ConstraintViolationBuilder buildConstraintViolationWithTemplate(String messageTemplate) {
        return builder(ConstraintViolationBuilder.class, messageTemplate);
    }

    @Override
    public <T> T unwrap(Class<T> type) {
        if (type.isInstance(this)) {
            return type.cast(this);
        }
        throw new ValidationException("Cannot unwrap constraint validator context to " + type.getName());
    }

    @Override
    public String getDefaultConstraintMessageTemplate() {
        return defaultTemplate;
    }

    @Override
    public ClockProvider getClockProvider() {
        return clock;
    }

    List<String> getViolationMessageTemplates() {
        if (defaultDisabled && customTemplates.isEmpty()) {
            throw new ValidationException("No constraint violation was created");
        }
        if (defaultDisabled) {
            return List.copyOf(customTemplates);
        }
        List<String> templates = new ArrayList<>();
        templates.add(defaultTemplate);
        templates.addAll(customTemplates);
        return templates;
    }

    @SuppressWarnings("unchecked")
    private <T> T builder(Class<T> type, String template) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, (_, method, _) -> {
            if (method.getName().equals("addConstraintViolation")) {
                customTemplates.add(template);
                return this;
            }
            if (method.getReturnType().isInterface()) {
                return builder(method.getReturnType(), template);
            }
            throw new ValidationException("Unsupported constraint violation builder method: " + method.getName());
        });
    }
}
