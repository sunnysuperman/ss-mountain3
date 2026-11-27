package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.core.env.MapPropertySource;
import org.springframework.web.bind.annotation.RequestBody;

import com.sunnysuperman.validation.api.NullToEmpty;
import com.sunnysuperman.validation.api.SetNull;
import com.sunnysuperman.validation.api.TrimToNull;
import com.sunnysuperman.validation.api.Validated;
import com.sunnysuperman.validation.api.exception.ValidationsException;

import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotNull;

class MountainValidationAdvisorTest {
    @Test
    void skipsConfigurationAndInfrastructureBeforeReadingValidationMetadata() {
        Validator validator = (Validator) Proxy.newProxyInstance(Validator.class.getClassLoader(),
                new Class<?>[] { Validator.class }, (_, method, _) -> {
                    throw new AssertionError("Unexpected validation call: " + method.getName());
                });
        var pointcut = new MountainValidationAdvisor(validator).getPointcut();

        assertFalse(AopUtils.canApply(pointcut, FullConfiguration.class));
        assertFalse(AopUtils.canApply(pointcut, LiteConfiguration.class));
        assertFalse(AopUtils.canApply(pointcut, InfrastructureComponent.class));
    }

    @Test
    void validatesAnnotatedMethodWithoutSpringValidatedMarker() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            AspectJProxyFactory proxyFactory = new AspectJProxyFactory(new Service());
            proxyFactory.addAdvisor(new MountainValidationAdvisor(factory.getValidator()));
            Service service = proxyFactory.getProxy();

            ValidationsException exception = assertThrows(ValidationsException.class, () -> service.echo(null));
            assertEquals("echo.value", exception.getInvalidFieldName());
            assertEquals("value is required", exception.getInvalidMessage());
            assertEquals("ready", service.echo("ready"));
        }
    }

    @Test
    void convertsParametersWithoutJakartaConstraints() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            AspectJProxyFactory proxyFactory = new AspectJProxyFactory(new Service());
            proxyFactory.addAdvisor(new MountainValidationAdvisor(factory.getValidator()));
            Service service = proxyFactory.getProxy();

            assertNull(service.clear(42));
            assertEquals("", service.empty(null));
        }
    }

    @Test
    void findsConstraintsDeclaredOnInterfaceWithClassProxy() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            AspectJProxyFactory proxyFactory = new AspectJProxyFactory(new InterfaceService());
            proxyFactory.setProxyTargetClass(true);
            proxyFactory.addAdvisor(new MountainValidationAdvisor(factory.getValidator()));
            InterfaceService service = proxyFactory.getProxy();

            assertThrows(ValidationsException.class, () -> service.echo(null));
            assertEquals("ready", service.echo("ready"));
        }
    }

    @Test
    void validatesConstrainedReturnValueAfterInvocation() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            AspectJProxyFactory proxyFactory = new AspectJProxyFactory(new Service());
            proxyFactory.addAdvisor(new MountainValidationAdvisor(factory.getValidator(), true));
            Service service = proxyFactory.getProxy();

            ValidationsException exception = assertThrows(ValidationsException.class, service::missing);
            assertEquals("missing.<return value>", exception.getInvalidFieldName());
        }
    }

    @Test
    void validatesReturnValueOfRequestBodyMethod() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            AspectJProxyFactory proxyFactory = new AspectJProxyFactory(new RequestBodyService());
            proxyFactory.addAdvisor(new MountainValidationAdvisor(factory.getValidator(), true));
            RequestBodyService service = proxyFactory.getProxy();

            assertThrows(ValidationsException.class, () -> service.missing("ready"));
        }
    }

    @Test
    void preprocessesAndValidatesBeforeCallingNestedCallbacks() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            AspectJProxyFactory proxyFactory = new AspectJProxyFactory(new PipelineService());
            proxyFactory.addAdvisor(new MountainValidationAdvisor(factory.getValidator()));
            PipelineService service = proxyFactory.getProxy();

            PipelineInput invalid = new PipelineInput("   ");
            ValidationsException exception = assertThrows(ValidationsException.class, () -> service.accept(invalid));
            assertEquals("accept.input.code", exception.getInvalidFieldName());
            assertEquals(0, invalid.completed);

            PipelineInput valid = new PipelineInput(" ready ");
            assertEquals("ready:1:1", service.accept(valid));
        }
    }

    @Test
    void processesValidReturnValueAfterConstraintValidation() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            AspectJProxyFactory proxyFactory = new AspectJProxyFactory(new PipelineService());
            proxyFactory.addAdvisor(new MountainValidationAdvisor(factory.getValidator(), true));
            PipelineService service = proxyFactory.getProxy();

            PipelineInput returned = service.produce();
            assertEquals("ready", returned.getCode());
            assertEquals(1, returned.completed);
        }
    }

    @Test
    void leavesReturnValueUntouchedByDefault() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            AspectJProxyFactory serviceFactory = new AspectJProxyFactory(new Service());
            serviceFactory.addAdvisor(new MountainValidationAdvisor(factory.getValidator()));
            assertNull(((Service) serviceFactory.getProxy()).missing());

            AspectJProxyFactory pipelineFactory = new AspectJProxyFactory(new PipelineService());
            pipelineFactory.addAdvisor(new MountainValidationAdvisor(factory.getValidator()));
            PipelineInput returned = ((PipelineService) pipelineFactory.getProxy()).produce();
            assertEquals(" ready ", returned.getCode());
            assertEquals(0, returned.completed);
        }
    }

    @Test
    void configurationPropertyEnablesReturnValueInterception() throws NoSuchMethodException {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource("test", Map.of("ss-mountain.validation.process-return-value", "true")));
            context.register(MountainValidationAutoConfiguration.class);
            context.refresh();
            MountainValidationAdvisor advisor = context.getBean(MountainValidationAdvisor.class);
            assertTrue(advisor.matches(Service.class.getMethod("missing"), Service.class));
        }
    }

    @Test
    void fieldConstraintDoesNotSelectUnannotatedSetter() throws NoSuchMethodException {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            MountainValidationAdvisor advisor = new MountainValidationAdvisor(factory.getValidator());
            assertFalse(advisor.matches(FieldAnnotatedService.class.getMethod("setCode", String.class),
                    FieldAnnotatedService.class));
            assertTrue(advisor.matches(AnnotatedSetterService.class.getMethod("setCode", String.class),
                    AnnotatedSetterService.class));
        }
    }

    @Test
    void requestBodyAloneDoesNotSelectMethod() throws NoSuchMethodException {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            MountainValidationAdvisor advisor = new MountainValidationAdvisor(factory.getValidator());
            assertFalse(advisor.matches(RequestBodyService.class.getMethod("missing", String.class),
                    RequestBodyService.class));
            assertTrue(advisor.matches(RequestBodyService.class.getMethod("accept", PipelineInput.class),
                    RequestBodyService.class));
        }
    }

    @Configuration
    static class FullConfiguration extends Service {
    }

    static class LiteConfiguration {
        @Bean
        Service service() {
            return new Service();
        }
    }

    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static class InfrastructureComponent extends Service {
    }

    static class Service {
        public String echo(@NotNull(message = "value is required") String value) {
            return value;
        }

        public Integer clear(@SetNull Integer value) {
            return value;
        }

        public String empty(@NullToEmpty String value) {
            return value;
        }

        @NotNull
        public String missing() {
            return null;
        }
    }

    static class FieldAnnotatedService {
        @NotNull
        private String code;

        public void setCode(String code) {
            this.code = code;
        }
    }

    static class AnnotatedSetterService {
        public void setCode(@NotNull String code) {
            // 该注解约束的是方法参数。
        }
    }

    interface Contract {
        String echo(@NotNull String value);
    }

    static class InterfaceService implements Contract {
        @Override
        public String echo(String value) {
            return value;
        }
    }

    static class RequestBodyService {
        @NotNull
        public String missing(@RequestBody String value) {
            return null;
        }

        public void accept(@Valid @RequestBody PipelineInput input) {
            // Spring MVC 在调用本方法前校验请求体。
        }
    }

    static class PipelineService {
        public String accept(@Valid PipelineInput input) {
            return input.getCode() + ":" + input.completed + ":" + input.child.completed;
        }

        @Valid
        public PipelineInput produce() {
            return new PipelineInput(" ready ");
        }
    }

    static class PipelineInput implements Validated {
        @TrimToNull
        @NotNull
        private String code;

        @Valid
        private final PipelineChild child = new PipelineChild();

        private int completed;

        PipelineInput(String code) {
            this.code = code;
        }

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

    static class PipelineChild implements Validated {
        private int completed;

        @Override
        public void validate() {
            completed++;
        }
    }
}
