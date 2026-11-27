package com.sunnysuperman.mountain.web.autoconfig;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import com.sunnysuperman.mountain.boot.BootProperties;
import com.sunnysuperman.mountain.boot.EnvHelper;

import jakarta.servlet.ServletException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

class WebValidationAutoConfigurationTest {
    @Test
    void allowsSpringValidatedAndUsesBootValidationWithoutMountainValidation() throws Exception {
        try (var context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            context.register(SpringValidationMvcConfiguration.class, BootProperties.class, EnvHelper.class,
                    WebValidationAutoConfiguration.class, SpringMethodController.class, SpringBodyController.class);
            context.refresh();

            assertFalse(context.containsBean("mountainValidator"));
            assertFalse(context.containsBean("mountainMvcConversionAdvisor"));
            var mvc = MockMvcBuilders.webAppContextSetup(context).build();

            var body = mvc.perform(post("/spring-body").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andReturn();
            assertInstanceOf(MethodArgumentNotValidException.class, body.getResolvedException());

            var method = assertThrows(ServletException.class,
                    () -> mvc.perform(get("/spring-method").param("id", "0")).andReturn());
            assertInstanceOf(ConstraintViolationException.class, method.getCause());
        }
    }

    @Test
    void startsWithoutUploadDirectoryWhenNoHandlerAcceptsMultipart() {
        try (var context = newContext(Map.of())) {
            context.refresh();
            assertTrue(context.isActive());
        }
    }

    @Test
    void rejectsMissingDirectoryWhenHandlerAcceptsMultipart() {
        try (var context = newContext(Map.of())) {
            context.register(UploadController.class);
            var error = assertThrows(IllegalArgumentException.class, context::refresh);
            assertTrue(error.getMessage().contains("Configure spring.servlet.multipart.location"));
        }
    }

    @Test
    void rejectsSystemTemporaryDirectory() {
        try (var context = newContext(
                Map.of("spring.servlet.multipart.location", System.getProperty("java.io.tmpdir")))) {
            context.register(UploadController.class);
            var error = assertThrows(IllegalArgumentException.class, context::refresh);
            assertTrue(error.getMessage().contains("must be outside temporary directories"));
        }
    }

    @Test
    void startsWithoutUploadDirectoryWhenMultipartIsDisabled() {
        try (var context = newContext(Map.of("spring.servlet.multipart.enabled", "false"))) {
            context.register(UploadController.class);
            context.refresh();
            assertTrue(context.isActive());
        }
    }

    @Test
    void leavesControllerCheckExecutorUnallocatedOutsideDevelopment() {
        try (var context = newContext(Map.of())) {
            context.refresh();
            var configuration = context.getBean(WebValidationAutoConfiguration.class);

            context.publishEvent(readyEvent(context));

            assertNull(ReflectionTestUtils.getField(configuration, "controllerChecks"));
        }
    }

    @Test
    void startsAndShutsDownControllerCheckExecutorOnceInDevelopment() throws InterruptedException {
        try (var context = newContext(Map.of())) {
            context.refresh();
            context.getBean(BootProperties.class).setDevelopment(true);
            var configuration = context.getBean(WebValidationAutoConfiguration.class);
            assertNull(ReflectionTestUtils.getField(configuration, "controllerChecks"));

            var event = readyEvent(context);
            context.publishEvent(event);

            var executor = assertInstanceOf(ExecutorService.class,
                    ReflectionTestUtils.getField(configuration, "controllerChecks"));
            assertTrue(executor.awaitTermination(3, TimeUnit.SECONDS));

            context.publishEvent(event);

            assertSame(executor, ReflectionTestUtils.getField(configuration, "controllerChecks"));
        }
    }

    private static ApplicationReadyEvent readyEvent(AnnotationConfigWebApplicationContext context) {
        return new ApplicationReadyEvent(new SpringApplication(MvcConfiguration.class), new String[0], context,
                Duration.ZERO);
    }

    private static AnnotationConfigWebApplicationContext newContext(Map<String, Object> properties) {
        var context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("testMultipart", properties));
        context.register(MvcConfiguration.class, BootProperties.class, EnvHelper.class,
                WebValidationAutoConfiguration.class);
        return context;
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    static class MvcConfiguration {
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({ WebMvcAutoConfiguration.class, ValidationAutoConfiguration.class })
    static class SpringValidationMvcConfiguration {
    }

    @RestController
    @Validated
    static class SpringMethodController {
        @GetMapping("/spring-method")
        public String read(@RequestParam("id") @Positive Long id) {
            return id.toString();
        }
    }

    @RestController
    static class SpringBodyController {
        @PostMapping("/spring-body")
        public String submit(@Validated(Create.class) @RequestBody SpringRequest request) {
            return request.value();
        }
    }

    interface Create {
    }

    record SpringRequest(@NotNull(groups = Create.class) String value) {
    }

    @RestController
    static class UploadController {
        @PostMapping("/upload")
        public String upload(MultipartFile file) {
            return file.getOriginalFilename();
        }
    }
}
