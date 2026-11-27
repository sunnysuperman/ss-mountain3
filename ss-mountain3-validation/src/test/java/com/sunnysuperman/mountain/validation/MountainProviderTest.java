package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.hibernate.validator.HibernateValidator;
import org.junit.jupiter.api.Test;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

class MountainProviderTest {
    @Test
    void collectsFieldViolationsAndHonorsGroups() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            Input input = new Input();
            input.name = "x";
            assertEquals(2, validator.validate(input).size());
            assertTrue(validator.validate(input).stream()
                    .allMatch(violation -> violation.getConstraintDescriptor() != null));
            assertEquals(1, validator.validate(input, Special.class).size());
            assertEquals(1, validator.validateProperty(input, "name").size());
            assertEquals(1, validator.validateValue(Input.class, "name", "x").size());
            var contactViolations = validator.validateValue(Input.class, "contacts", List.of("bad"));
            assertEquals(1, contactViolations.size());
            var contactViolation = contactViolations.iterator().next();
            assertEquals("contacts[0].<list element>", contactViolation.getPropertyPath().toString());
            assertEquals("invalid email address", contactViolation.getMessage());
            assertEquals(Email.class, contactViolation.getConstraintDescriptor().getAnnotation().annotationType());
            assertTrue(validator.validateProperty(input, "plain").isEmpty());
            assertTrue(validator.getConstraintsForClass(Input.class).isBeanConstrained());
            assertFalse(validator.getConstraintsForClass(Input.class).getConstrainedProperties().isEmpty());
        }
    }

    @Test
    void springBindingReceivesFieldErrorsFromMountainProvider() {
        try (LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean()) {
            validator.afterPropertiesSet();
            Input input = new Input();
            input.name = "x";
            BeanPropertyBindingResult errors = new BeanPropertyBindingResult(input, "input");
            validator.validate(input, errors);
            assertEquals(2, errors.getErrorCount());
            assertTrue(errors.hasFieldErrors("name"));
            assertTrue(errors.hasFieldErrors("required"));

            input.name = "valid";
            input.required = "present";
            input.children = List.of(new Child());
            BeanPropertyBindingResult nestedErrors = new BeanPropertyBindingResult(input, "input");
            validator.validate(input, nestedErrors);
            assertTrue(nestedErrors.hasFieldErrors("children[0].required"), nestedErrors.toString());
        }
    }

    @Test
    void usesDeclaredJakartaConstraintValidatorsAndConfiguredClock() {
        Clock fixed = Clock.fixed(Instant.parse("2026-11-18T12:00:00Z"), ZoneOffset.UTC);
        try (ValidatorFactory factory = Validation.byProvider(HibernateValidator.class).configure()
                .clockProvider(() -> fixed).buildValidatorFactory()) {
            var validator = factory.getValidator();
            CustomInput input = new CustomInput();
            input.code = "bad";
            input.when = Instant.parse("2026-11-18T11:00:00Z");
            assertEquals(2, validator.validate(input).size());
            assertTrue(validator.validate(input).stream()
                    .anyMatch(violation -> violation.getMessage().equals("bad code")));
        }
    }

    @Test
    void validatesCascadedListsAndMethodParameters() throws NoSuchMethodException {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            Input input = new Input();
            input.name = "valid";
            input.children = List.of(new Child());
            assertTrue(validator.validate(input).stream()
                    .anyMatch(violation -> violation.getPropertyPath().toString().contains("children[0].required")));
            assertTrue(validator.validate(input).stream()
                    .anyMatch(violation -> violation.getLeafBean() == input.children.getFirst()));

            Method method = Service.class.getMethod("run", String.class);
            assertEquals(1,
                    validator.forExecutables().validateParameters(new Service(), method, new Object[] { null }).size());
            Method childMethod = Service.class.getMethod("child", Child.class);
            assertEquals(1, validator.forExecutables()
                    .validateParameters(new Service(), childMethod, new Object[] { new Child() }).size());
            Method contacts = Service.class.getMethod("contacts", List.class);
            assertEquals(1, validator.forExecutables()
                    .validateParameters(new Service(), contacts, new Object[] { List.of("bad") }).size());
        }
    }

    public static class CodeValidator implements ConstraintValidator<Code, String> {
        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            if (value != null && value.startsWith("ok-")) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate("bad code").addConstraintViolation();
            return false;
        }
    }

    interface Special {
    }

    static class Input {
        @Size(min = 2)
        String name;

        @NotNull
        String required;

        @NotNull(groups = Special.class)
        String special;

        @Valid
        List<Child> children;

        List<@Email(message = "invalid email address") String> contacts;

        String plain;
    }

    static class Child {
        @NotNull
        String required;
    }

    static class Service {
        public void run(@NotNull String value) {
            // 此处验证方法参数约束。
        }

        public void child(@Valid Child value) {
            // 此处验证方法参数的级联校验。
        }

        public void contacts(List<@Email String> values) {
            // 此处验证容器参数的元素约束。
        }
    }

    @Target({ ElementType.FIELD })
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = CodeValidator.class)
    @interface Code {
        String message() default "invalid code";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    static class CustomInput {
        @Code
        String code;

        @Future
        Instant when;
    }
}
