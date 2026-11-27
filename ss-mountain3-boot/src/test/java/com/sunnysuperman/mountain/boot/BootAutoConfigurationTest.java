package com.sunnysuperman.mountain.boot;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Scope;

class BootAutoConfigurationTest {
    @Test
    void derivesScanPackagesFromTheApplicationAnnotation() {
        SpringApplication application = new SpringApplication(ScanFixture.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application
                .setDefaultProperties(Map.of("spring.main.banner-mode", "off", "test.scan-package", "example.events"));
        try (var context = application.run()) {
            assertArrayEquals(new String[] { "example.events", "example.entities" },
                    context.getBean(BootProperties.class).getScanPackages());
        }
    }

    @Test
    void registersBootBeansWithoutExplicitImports() {
        SpringApplication application = new SpringApplication(Fixture.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setDefaultProperties(Map.of("spring.main.banner-mode", "off", "spring.application.name",
                "mountain-boot-test", "ss-mountain.boot.development", "true", "ss-mountain.boot.scan-packages",
                "com.sunnysuperman.test"));

        try (var context = application.run()) {
            BootProperties properties = context.getBean(BootProperties.class);
            EnvHelper envHelper = context.getBean(EnvHelper.class);
            context.getBean(ComponentManager.class);
            ComponentHolder<PrototypeComponent> holder = new ComponentHolder<>(PrototypeComponent.class);

            assertArrayEquals(new String[] { "com.sunnysuperman.test" }, properties.getScanPackages());
            assertEquals(1, context.getBeansOfType(BootProperties.class).size());
            assertEquals(1, context.getBeansOfType(EnvHelper.class).size());
            assertEquals(1, context.getBeansOfType(ComponentManager.class).size());
            assertEquals("mountain-boot-test", envHelper.getApplicationName());
            assertTrue(envHelper.isDevelopment());
            assertSame(properties, ComponentManager.get(BootProperties.class));
            assertSame(properties, ComponentManager.get("bootProperties"));
            assertTrue(ComponentManager.findForList(BootProperties.class).contains(properties));
            assertNotSame(ComponentManager.get(PrototypeComponent.class),
                    ComponentManager.get(PrototypeComponent.class));
            assertSame(holder.get(), holder.get());
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class Fixture {
        @Bean
        @Scope("prototype")
        PrototypeComponent prototypeComponent() {
            return new PrototypeComponent();
        }
    }

    static class PrototypeComponent {
    }

    @SpringBootApplication(scanBasePackages = { "${test.scan-package}", "example.entities" })
    static class ScanFixture {
    }
}
