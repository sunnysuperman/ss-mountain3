package com.sunnysuperman.mountain.validation.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import com.sunnysuperman.mountain.boot.BootProperties;
import com.sunnysuperman.mountain.boot.EnvHelper;
import com.sunnysuperman.mountain.validation.MountainMvcValidationAutoConfiguration;
import com.sunnysuperman.mountain.validation.MountainValidationAutoConfiguration;
import com.sunnysuperman.mountain.validation.ValidationHelper;
import com.sunnysuperman.mountain.web.autoconfig.WebValidationAutoConfiguration;
import com.sunnysuperman.validation.api.TrimToNull;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

class MvcValidationFlowTest {
    @Test
    void convertsBeforeJakartaValidationAndRunsCallbackOnlyAfterSuccess() throws Exception {
        try (var context = newContext(Controller.class)) {
            context.refresh();
            assertNotNull(context.getBean(MountainMvcConversionAdvisor.class));
            var mvc = MockMvcBuilders.webAppContextSetup(context).build();

            var invalid = mvc.perform(post("/validate").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"code\":\"   \",\"child\":{}}")).andReturn();
            assertEquals(400, invalid.getResponse().getStatus());

            var valid = mvc.perform(post("/validate").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"code\":\" ready \",\"child\":{}}")).andReturn();
            assertEquals(200, valid.getResponse().getStatus());
            assertEquals("ready:1:1", valid.getResponse().getContentAsString());

            var handledInvalid = mvc.perform(post("/validate-errors").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"code\":\"   \",\"child\":{}}")).andReturn();
            assertEquals(200, handledInvalid.getResponse().getStatus());
            assertEquals("invalid:0:0", handledInvalid.getResponse().getContentAsString());

            var invalidMixed = mvc.perform(post("/validate-mixed").param("id", "0")
                    .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"ready\",\"child\":{}}")).andReturn();
            assertInstanceOf(HandlerMethodValidationException.class, invalidMixed.getResolvedException());
        }
    }

    @Test
    void selectsMountainValidatorWhenMvcAlsoCreatesAJakartaValidator() {
        try (var context = newContext(Controller.class)) {
            context.refresh();

            var mvcValidator = assertInstanceOf(Validator.class, context.getBean("mvcValidator"));
            var primaryValidator = context.getBean(Validator.class);
            assertSame(context.getBean("mountainValidator"), primaryValidator);
            assertNotSame(mvcValidator, primaryValidator);
            assertNotNull(context.getBean(ValidationHelper.class));
        }
    }

    @Test
    void backsOffWhenApplicationSuppliesItsPrimaryJakartaValidator() {
        try (var context = newContext(ApplicationValidatorConfiguration.class)) {
            context.refresh();

            assertFalse(context.containsBean("mountainValidator"));
            assertSame(context.getBean("applicationValidator"), context.getBean(Validator.class));
            assertNotNull(context.getBean(ValidationHelper.class));
        }
    }

    @Test
    void checksSpringValidatedOnMountainControllersOnlyInDevelopment() throws InterruptedException {
        try (var context = newContext(SpringValidatedController.class)) {
            context.refresh();
            var configuration = context.getBean(WebValidationAutoConfiguration.class);
            var ready = new ApplicationReadyEvent(new SpringApplication(MvcConfiguration.class), new String[0], context,
                    Duration.ZERO);
            context.publishEvent(ready);
            assertNull(ReflectionTestUtils.getField(configuration, "controllerChecks"));

            var properties = context.getBean(BootProperties.class);
            properties.setDevelopment(true);
            properties.setStrictMode(false);
            var logger = (Logger) LoggerFactory.getLogger(WebValidationAutoConfiguration.class);
            var appender = new ListAppender<ILoggingEvent>() {
                @Override
                protected void append(ILoggingEvent event) {
                    event.prepareForDeferredProcessing();
                    super.append(event);
                }
            };
            appender.start();
            logger.addAppender(appender);
            try {
                context.publishEvent(ready);
                var executor = assertInstanceOf(ExecutorService.class,
                        ReflectionTestUtils.getField(configuration, "controllerChecks"));
                assertTrue(executor.awaitTermination(3, TimeUnit.SECONDS));

                var log = appender.list.stream()
                        .filter(event -> event.getFormattedMessage()
                                .contains("@Validated is not supported on MVC controllers with Mountain Validation"))
                        .findFirst().orElseThrow();
                assertEquals("web-validation", log.getThreadName());
                String controller = SpringValidatedController.class.getName();
                String message = log.getFormattedMessage();
                assertTrue(message.lines().anyMatch(controller::equals));
                assertTrue(message.lines().anyMatch((controller + "#read")::equals));
                assertTrue(message.lines().anyMatch((controller + "#read parameter 0")::equals));
            } finally {
                logger.detachAppender(appender);
                appender.stop();
            }
        }
    }

    private static AnnotationConfigWebApplicationContext newContext(Class<?> additionalConfiguration) {
        var context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(MvcConfiguration.class, BootProperties.class, EnvHelper.class,
                WebValidationAutoConfiguration.class, additionalConfiguration);
        return context;
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({ AopAutoConfiguration.class, WebMvcAutoConfiguration.class,
            MountainValidationAutoConfiguration.class, MountainMvcValidationAutoConfiguration.class })
    static class MvcConfiguration {
    }

    @Configuration(proxyBeanMethods = false)
    static class ApplicationValidatorConfiguration {
        @Bean
        @Primary
        public LocalValidatorFactoryBean applicationValidator() {
            return new LocalValidatorFactoryBean();
        }
    }

    @RestController
    @Validated
    static class SpringValidatedController {
        @GetMapping("/validated")
        @Validated
        public String read(@Validated @RequestParam("value") String value) {
            return value;
        }
    }

    @RestController
    static class Controller {
        @PostMapping("/validate")
        public String submit(@Valid @RequestBody Input input) {
            return input.getCode() + ":" + input.completed + ":" + input.child.completed;
        }

        @PostMapping("/validate-errors")
        public String submitWithErrors(@Valid @RequestBody Input input, BindingResult errors) {
            return errors.hasErrors() ? "invalid:" + input.completed + ":" + input.child.completed : "valid";
        }

        @PostMapping("/validate-mixed")
        public String submitMixed(@Valid @RequestBody Input input, @RequestParam("id") @Positive Long id) {
            return input.getCode() + ":" + id;
        }
    }

    static class Input implements com.sunnysuperman.validation.api.Validated {
        @TrimToNull
        @NotNull
        private String code;

        @Valid
        private Child child;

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

        public Child getChild() {
            return child;
        }

        public void setChild(Child child) {
            this.child = child;
        }
    }

    static class Child implements com.sunnysuperman.validation.api.Validated {
        private int completed;

        @Override
        public void validate() {
            completed++;
        }
    }
}
