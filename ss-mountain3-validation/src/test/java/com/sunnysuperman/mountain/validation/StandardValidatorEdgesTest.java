package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.ServiceLoader;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.validation.beanvalidation.OptionalValidatorFactoryBean;

import com.sunnysuperman.mountain.validation.validator.FutureValidator;
import com.sunnysuperman.validation.api.exception.ValidationsException;

import jakarta.validation.Validation;
import jakarta.validation.ValidationProviderResolver;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.spi.ValidationProvider;

class StandardValidatorEdgesTest {
    @Test
    void validatesEmailDomainsAndQuotedLocalParts() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            for (String valid : new String[] { "user@bücher.example", "\"quoted local\"@example.com",
                    "u@[127.0.0.1]" }) {
                assertTrue(factory.getValidator().validateValue(StandardDefinitions.class, "email", valid).isEmpty());
            }
            for (String invalid : new String[] { ".user@example.com", "user..name@example.com", "user@example.com.",
                    "user@bad_domain.com", "\"unfinished@example.com" }) {
                assertTrue(
                        !factory.getValidator().validateValue(StandardDefinitions.class, "email", invalid).isEmpty());
            }
        }
    }

    @Test
    void discoversJakartaProviderAndValidatesThroughTheStandardApi() {
        assertEquals(MountainValidationProvider.class,
                ServiceLoader.load(ValidationProvider.class).findFirst().orElseThrow().getClass());
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().validate(new ProviderInput());
            assertEquals(1, violations.size());
            assertEquals("required", violations.iterator().next().getPropertyPath().toString());
        }
    }

    @Test
    void springValidatorUsesTheJakartaProvider() {
        try (LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean()) {
            validator.afterPropertiesSet();
            assertEquals(1, validator.validate(new ProviderInput()).size());
        }
    }

    @Test
    void springOptionalValidatorDoesNotFallBackToAnEmptyValidator() {
        try (OptionalValidatorFactoryBean validator = new OptionalValidatorFactoryBean()) {
            validator.afterPropertiesSet();
            ProviderInput input = new ProviderInput();
            BeanPropertyBindingResult errors = new BeanPropertyBindingResult(input, "input");
            validator.validate(input, errors);
            assertEquals(1, errors.getErrorCount());
        }
    }

    @Test
    void springCreatesMountainValidatorAndMethodAdvisor() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(ValidationProviderResolver.class,
                    () -> () -> List.of(new MountainValidationProvider()));
            context.register(MountainValidationAutoConfiguration.class);
            context.refresh();
            assertTrue(context.containsBean("mountainValidationAdvisor"));
            assertTrue(context.containsBean("mountainValidator"));
            assertEquals(MountainJakartaValidator.class,
                    context.getBean(LocalValidatorFactoryBean.class).getValidator().getClass());
        }
    }

    @Test
    void springCanSelectHibernateWhenItIsAddedByTheApplication() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(
                MountainValidationAutoConfiguration.class)) {
            assertTrue(context.getBean(LocalValidatorFactoryBean.class).getValidator().getClass().getName()
                    .startsWith("org.hibernate.validator."));
        }
    }

    @Test
    void temporalValidatorsCanUseAnExplicitClockForBoundaryChecks() throws NoSuchFieldException {
        Future annotation = StandardDefinitions.class.getDeclaredField("future").getAnnotation(Future.class);
        FutureValidator validator = new FutureValidator(
                Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC));
        ValidationContext context = new ValidationContext();
        context.pushField("value");
        context.setAnnotation(annotation);
        Instant afterBoundary = Instant.parse("2026-11-04T12:00:00.001Z");
        Instant atBoundary = Instant.parse("2026-11-04T12:00:00Z");
        assertDoesNotThrow(() -> validator.validate(afterBoundary, context));
        assertThrows(ValidationsException.class, () -> validator.validate(atBoundary, context));
    }

    static class StandardDefinitions {
        @Email
        String email;
        @Future
        Instant future;
    }

    static class ProviderInput {
        @NotNull
        String required;
    }
}
