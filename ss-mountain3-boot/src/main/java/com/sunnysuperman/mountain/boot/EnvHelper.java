package com.sunnysuperman.mountain.boot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;

import jakarta.annotation.Resource;

public class EnvHelper {
    @Value("${spring.application.name:}")
    private String applicationName;

    @Resource
    private Environment env;

    @Resource
    private BootProperties bootProperties;

    public void setEnv(Environment env) {
        this.env = env;
    }

    public Environment getEnv() {
        return env;
    }

    public String getApplicationName() {
        return applicationName;
    }

    public String getProfile() {
        return env.getActiveProfiles()[0];
    }

    public boolean isDevelopment() {
        return bootProperties.isDevelopment();
    }

    public boolean isStrictMode() {
        return bootProperties.isStrictMode();
    }
}
