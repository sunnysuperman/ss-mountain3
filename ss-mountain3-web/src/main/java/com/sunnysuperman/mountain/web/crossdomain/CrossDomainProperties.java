package com.sunnysuperman.mountain.web.crossdomain;

import java.util.List;

public class CrossDomainProperties {
    private boolean enabled;
    private List<String> allowedOrigins = List.of();
    private List<String> allowedMethods = List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
    private List<String> allowedHeaders = List.of("Content-Type", "Authorization");

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public List<String> getAllowedOrigins() {
        return allowedOrigins;
    }

    public void setAllowedOrigins(List<String> allowedOrigins) {
        if (allowedOrigins.contains("*")) {
            throw new IllegalArgumentException("Configure explicit trusted CORS origins");
        }
        this.allowedOrigins = List.copyOf(allowedOrigins);
    }

    public List<String> getAllowedMethods() {
        return allowedMethods;
    }

    public void setAllowedMethods(List<String> allowedMethods) {
        this.allowedMethods = List.copyOf(allowedMethods);
    }

    public List<String> getAllowedHeaders() {
        return allowedHeaders;
    }

    public void setAllowedHeaders(List<String> allowedHeaders) {
        this.allowedHeaders = List.copyOf(allowedHeaders);
    }
}
