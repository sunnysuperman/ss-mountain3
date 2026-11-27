package com.sunnysuperman.mountain.validation;

import java.io.Serial;
import java.lang.annotation.Annotation;

import com.sunnysuperman.validation.api.exception.ValidationsException;

public class ContextValidationsException extends ValidationsException {
    @Serial
    private static final long serialVersionUID = 1L;

    private final transient Annotation annotation;

    public ContextValidationsException(ValidationContext context, String invalidMessage) {
        super(context.canonicalFieldName(), invalidMessage);
        annotation = context.getAnnotation();
    }

    public Annotation getAnnotation() {
        return annotation;
    }
}
