package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.validation.beanvalidation.MethodValidationAdapter;
import org.springframework.validation.method.ParameterErrors;

import jakarta.validation.ElementKind;
import jakarta.validation.Path;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;

class ExecutableValidationPathTest {
    @Test
    void exposesParameterIndexAndArgumentsToSpring() throws NoSuchMethodException {
        try (var factory = Validation.byProvider(MountainValidationProvider.class).configure()
                .buildValidatorFactory()) {
            var validator = factory.getValidator();
            var target = new Service("ready");
            var method = Service.class.getMethod("get", Long.class);
            Object[] arguments = { null };
            var violation = validator.forExecutables().validateParameters(target, method, arguments).iterator().next();
            var nodes = violation.getPropertyPath().iterator();
            assertEquals(ElementKind.METHOD, nodes.next().getKind());
            var parameter = nodes.next().as(Path.ParameterNode.class);
            assertEquals(0, parameter.getParameterIndex());
            assertEquals("id", parameter.getName());
            assertArrayEquals(arguments, violation.getExecutableParameters());
            var result = new MethodValidationAdapter(validator).validateArguments(target, method, null, arguments,
                    new Class<?>[0]);
            assertEquals("id is required", result.getAllErrors().getFirst().getDefaultMessage());
        }
    }

    @Test
    void adaptsCascadedAndContainerParameterViolations() throws NoSuchMethodException {
        try (var factory = Validation.byProvider(MountainValidationProvider.class).configure()
                .buildValidatorFactory()) {
            var adapter = new MethodValidationAdapter(factory.getValidator());
            var target = new Service("ready");
            var nested = adapter.validateArguments(target, Service.class.getMethod("save", Input.class), null,
                    new Object[] { new Input() }, new Class<?>[0]);
            var errors = assertInstanceOf(ParameterErrors.class, nested.getParameterValidationResults().getFirst());
            assertEquals("name", errors.getFieldError().getField());
            var container = adapter.validateArguments(target, Service.class.getMethod("contacts", List.class), null,
                    new Object[] { List.of("bad") }, new Class<?>[0]);
            assertEquals(0, container.getParameterValidationResults().getFirst().getContainerIndex());
        }
    }

    @Test
    void exposesReturnValueAndConstructorNodes() throws NoSuchMethodException {
        try (var factory = Validation.byProvider(MountainValidationProvider.class).configure()
                .buildValidatorFactory()) {
            var validator = factory.getValidator();
            var target = new Service("ready");
            var method = Service.class.getMethod("output");
            var invalid = new Input();
            var violation = validator.forExecutables().validateReturnValue(target, method, invalid).iterator().next();
            var nodes = violation.getPropertyPath().iterator();
            assertEquals(ElementKind.METHOD, nodes.next().getKind());
            assertEquals(ElementKind.RETURN_VALUE, nodes.next().getKind());
            assertSame(invalid, violation.getExecutableReturnValue());
            var result = new MethodValidationAdapter(validator).validateReturnValue(target, method, null, invalid,
                    new Class<?>[0]);
            assertTrue(result.isForReturnValue());
            var constructor = Service.class.getConstructor(String.class);
            var parameterViolation = validator.forExecutables()
                    .validateConstructorParameters(constructor, new Object[] { null }).iterator().next();
            var constructorNodes = parameterViolation.getPropertyPath().iterator();
            assertEquals(ElementKind.CONSTRUCTOR, constructorNodes.next().getKind());
            assertEquals(0, constructorNodes.next().as(Path.ParameterNode.class).getParameterIndex());
        }
    }

    static class Service {
        public Service(@NotNull String name) {
            // Constructor parameter constraint used by this test.
        }

        public void get(@NotNull(message = "id is required") Long id) {
            // Method parameter constraint used by this test.
        }

        public void save(@Valid Input input) {
            // Cascaded parameter constraint used by this test.
        }

        public void contacts(List<@Email String> contacts) {
            // Container parameter constraint used by this test.
        }

        @Valid
        public Input output() {
            return new Input();
        }
    }

    static class Input {
        @NotNull
        String name;
    }
}
