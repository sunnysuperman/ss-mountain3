package com.sunnysuperman.mountain.boot;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class BootAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    @ConfigurationProperties("ss-mountain.boot")
    public BootProperties bootProperties() {
        return new BootProperties();
    }

    @Bean
    @ConditionalOnMissingBean
    public EnvHelper envHelper() {
        return new EnvHelper();
    }

    @Bean
    @ConditionalOnMissingBean
    public ComponentManager componentManager() {
        return new ComponentManager();
    }
}
