package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;

import com.sunnysuperman.validation.api.TrimToNull;
import com.sunnysuperman.validation.api.Validated;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

class ConfigurationPropertiesPipelineTest {
    private static final AtomicInteger EMBEDDING_VALIDATIONS = new AtomicInteger();

    @Test
    void normalizesAndValidatesBeforeNestedCallbacks() {
        try (var context = context(" ready ")) {
            Input input = context.getBean(Input.class);
            assertEquals("ready", input.getCode());
            assertEquals(1, input.completed);
            assertEquals(1, input.child.completed);
        }
    }

    @Test
    void rejectsNormalizedInvalidConfigurationBeforeCallbacks() {
        assertThrows(RuntimeException.class, () -> context("   "));
    }

    @Test
    void validatesConfigurationWithoutSpringValidatedMarker() {
        try (var context = plainContext(" ready ")) {
            PlainInput input = context.getBean(PlainInput.class);
            assertEquals("ready", input.getCode());
            assertEquals(1, input.completed);
        }
        assertThrows(RuntimeException.class, () -> plainContext("   "));
    }

    @Test
    void processesConfigurationDefaultsWithoutExternalProperties() {
        try (var context = new AnnotationConfigApplicationContext(MountainValidationAutoConfiguration.class,
                DefaultConfiguration.class)) {
            DefaultInput input = context.getBean(DefaultInput.class);
            assertEquals("ready", input.getCode());
            assertEquals(1, input.completed);
        }
    }

    @Test
    void processesConfigurationPropertiesOnBeanFactoryMethod() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("test", Map.of("factory.code", " ready ")));
        context.register(MountainValidationAutoConfiguration.class, FactoryConfiguration.class);
        context.refresh();
        try (context) {
            PlainInput input = context.getBean(PlainInput.class);
            assertEquals("ready", input.getCode());
            assertEquals(1, input.completed);
        }
    }

    @Test
    void validatesNestedConfigurationOnceWithoutSpringValidatedMarker() {
        EMBEDDING_VALIDATIONS.set(0);
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("test", Map.of("nested.embeddings[0].code", "ready")));
        context.register(MountainValidationAutoConfiguration.class, NestedConfiguration.class);
        context.refresh();
        try (context) {
            assertEquals(1, context.getBean(NestedInput.class).getEmbeddings().size());
            assertEquals(1, EMBEDDING_VALIDATIONS.get());
        }
    }

    private static AnnotationConfigApplicationContext context(String code) {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("test", Map.of("pipeline.code", code)));
        context.register(MountainValidationAutoConfiguration.class, TestConfiguration.class);
        context.refresh();
        return context;
    }

    private static AnnotationConfigApplicationContext plainContext(String code) {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("test", Map.of("plain.code", code)));
        context.register(MountainValidationAutoConfiguration.class, PlainConfiguration.class);
        context.refresh();
        return context;
    }

    @ConfigurationProperties("pipeline")
    @org.springframework.validation.annotation.Validated
    public static class Input implements Validated {
        @TrimToNull
        @NotNull
        private String code;

        @Valid
        private final Child child = new Child();

        private int completed;

        @Override
        public void validate() {
            completed++;
        }

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }
    }

    public static class Child implements Validated {
        private int completed;

        @Override
        public void validate() {
            completed++;
        }
    }

    @ConfigurationProperties("nested")
    public static class NestedInput {
        private List<@Valid EmbeddingInput> embeddings;

        public List<EmbeddingInput> getEmbeddings() {
            return embeddings;
        }

        public void setEmbeddings(List<EmbeddingInput> embeddings) {
            this.embeddings = embeddings;
        }
    }

    public static class EmbeddingInput {
        @CountValidation
        private String code;

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }
    }

    @Target(ElementType.FIELD)
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = CountingValidator.class)
    public @interface CountValidation {
        String message() default "invalid";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class CountingValidator implements ConstraintValidator<CountValidation, String> {
        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            EMBEDDING_VALIDATIONS.incrementAndGet();
            return true;
        }
    }

    @ConfigurationProperties("plain")
    public static class PlainInput implements Validated {
        @TrimToNull
        @NotNull
        private String code;

        private int completed;

        @Override
        public void validate() {
            completed++;
        }

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }
    }

    @ConfigurationProperties("defaults")
    @org.springframework.validation.annotation.Validated
    public static class DefaultInput implements Validated {
        @TrimToNull
        @NotNull
        private String code = " ready ";

        private int completed;

        @Override
        public void validate() {
            completed++;
        }

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(Input.class)
    static class TestConfiguration {
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(PlainInput.class)
    static class PlainConfiguration {
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(DefaultInput.class)
    static class DefaultConfiguration {
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties
    static class FactoryConfiguration {
        @Bean
        @ConfigurationProperties("factory")
        PlainInput factoryInput() {
            return new PlainInput();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(NestedInput.class)
    static class NestedConfiguration {
    }
}
