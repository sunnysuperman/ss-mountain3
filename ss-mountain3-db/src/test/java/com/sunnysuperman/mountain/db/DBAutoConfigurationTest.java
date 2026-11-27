package com.sunnysuperman.mountain.db;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.transaction.PlatformTransactionManager;

class DBAutoConfigurationTest {
    @Test
    void usesMountainDataSourceWithoutGlobalExclusions() {
        SpringApplication application = new SpringApplication(Fixture.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setDefaultProperties(Map.of("spring.main.banner-mode", "off", "spring.application.name",
                "mountain-db-test", "spring.sql.init.mode", "never", "ss-mountain.db.datasource.jdbc-url",
                "jdbc:mysql://localhost/test"));

        try (var context = application.run()) {
            assertEquals(1, context.getBeansOfType(DataSource.class).size());
            assertEquals(1, context.getBeansOfType(PlatformTransactionManager.class).size());
            assertEquals("dataSource", context.getBeanNamesForType(DataSource.class)[0]);
        }
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class Fixture {
    }
}
