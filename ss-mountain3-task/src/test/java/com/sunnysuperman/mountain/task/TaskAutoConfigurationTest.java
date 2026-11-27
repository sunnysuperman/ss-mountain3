package com.sunnysuperman.mountain.task;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.context.ConfigurableApplicationContext;

class TaskAutoConfigurationTest {
    @Test
    void registersAutoConfigurationForSpringBoot() {
        var candidates = ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader());
        assertTrue(candidates.getCandidates().contains(TaskAutoConfiguration.class.getName()));
    }

    @Test
    void startsWithRegisteredAutoConfiguration() {
        SpringApplication application = new SpringApplication(TestApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setDefaultProperties(Map.of("ss-mountain.task.generic.enabled", "false",
                "ss-mountain.task.scheduled.enabled", "false", "ss-mountain.task.parallel.enabled", "false"));
        try (ConfigurableApplicationContext context = application.run()) {
            assertNotNull(context.getBean(TaskHelper.class));
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestApplication {
    }
}
