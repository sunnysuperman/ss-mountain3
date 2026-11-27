package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import com.sunnysuperman.validation.api.TrimToNull;
import com.sunnysuperman.validation.api.Validated;
import com.sunnysuperman.validation.api.exception.ValidationsException;

import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.ValidationException;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

class ValidationHelperTest {
    @Test
    void springHelperConvertsThenValidatesThenRunsCascadedCallbacks() {
        try (var context = new AnnotationConfigApplicationContext(MountainValidationAutoConfiguration.class)) {
            ValidationHelper helper = context.getBean(ValidationHelper.class);
            List<String> callbacks = new ArrayList<>();
            Input input = new Input(" ok ", new Child(callbacks));

            helper.validate(input);

            assertEquals("ok", input.getCode());
            assertEquals(List.of("child", "ok"), callbacks);
        }
    }

    @Test
    void validatesRootCollectionsAndArraysBeforeRunningAnyCallback() {
        try (var context = new AnnotationConfigApplicationContext(MountainValidationAutoConfiguration.class)) {
            ValidationHelper helper = context.getBean(ValidationHelper.class);
            List<String> callbacks = new ArrayList<>();
            Input valid = new Input(" ok ", new Child(callbacks));
            Input invalid = new Input("   ", new Child(callbacks));
            List<Object> inputs = new ArrayList<>();
            inputs.add(valid);
            inputs.add(new Input[] { invalid });
            inputs.add(inputs);

            assertThrows(ValidationsException.class, () -> helper.validate(inputs));
            assertTrue(callbacks.isEmpty());
            assertEquals("ok", valid.getCode());
        }
    }

    @Test
    void constraintFailurePreservesFieldAndMessageAndStopsCallbacks() {
        try (var factory = Validation.byProvider(MountainValidationProvider.class).configure()
                .buildValidatorFactory()) {
            ValidationHelper helper = new ValidationHelper(factory.getValidator());
            List<String> callbacks = new ArrayList<>();
            Input input = new Input("   ", new Child(callbacks));

            ValidationsException violation = assertThrows(ValidationsException.class, () -> helper.validate(input));
            assertEquals("code", violation.getInvalidFieldName());
            assertEquals("code is required", violation.getInvalidMessage());
            assertNull(input.getCode());
            assertTrue(callbacks.isEmpty());
        }
    }

    @Test
    void usesConvertedRecordForConstraintsAndCallback() {
        try (var factory = Validation.byProvider(MountainValidationProvider.class).configure()
                .buildValidatorFactory()) {
            ValidationHelper helper = new ValidationHelper(factory.getValidator());
            List<String> callbacks = new ArrayList<>();

            helper.validate(new RecordInput(" ok ", callbacks));

            assertEquals(List.of("ok"), callbacks);
        }
    }

    @Test
    void preservesCallbackValidationExceptionAndAcceptsNull() {
        try (var factory = Validation.byProvider(MountainValidationProvider.class).configure()
                .buildValidatorFactory()) {
            ValidationHelper helper = new ValidationHelper(factory.getValidator());
            ValidationsException failure = new ValidationsException("code", "invalid input");
            Validated input = () -> {
                throw failure;
            };

            assertSame(failure, assertThrows(ValidationsException.class, () -> helper.validate(input)));
            helper.validate(null);
        }
    }

    @Test
    void convertsJakartaValidationExceptionAndPreservesItsCause() {
        try (var factory = Validation.byProvider(MountainValidationProvider.class).configure()
                .buildValidatorFactory()) {
            ValidationHelper helper = new ValidationHelper(factory.getValidator());
            ValidationException failure = new ValidationException("invalid input");
            Validated input = () -> {
                throw failure;
            };

            ValidationsException converted = assertThrows(ValidationsException.class, () -> helper.validate(input));
            assertSame(failure, converted.getCause());
            assertEquals(failure.getMessage(), converted.getMessage());
            assertEquals(failure.getMessage(), converted.getInvalidMessage());
        }
    }

    static class Input implements Validated {
        @TrimToNull
        @NotNull(message = "code is required")
        @Size(max = 2)
        private String code;

        @Valid
        private final Child child;

        Input(String code, Child child) {
            this.code = code;
            this.child = child;
        }

        @Override
        public void validate() {
            child.callbacks().add(code);
        }

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }
    }

    record Child(List<String> callbacks) implements Validated {
        @Override
        public void validate() {
            callbacks.add("child");
        }
    }

    record RecordInput(@TrimToNull @Size(max = 2) String code, List<String> callbacks) implements Validated {
        @Override
        public void validate() {
            callbacks.add(code);
        }
    }
}
