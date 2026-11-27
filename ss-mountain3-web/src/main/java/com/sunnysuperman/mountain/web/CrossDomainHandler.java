package com.sunnysuperman.mountain.web;

import java.io.IOException;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.cors.DefaultCorsProcessor;

import com.sunnysuperman.mountain.web.crossdomain.CrossDomainProperties;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public final class CrossDomainHandler {
    private static final DefaultCorsProcessor PROCESSOR = new DefaultCorsProcessor();

    private CrossDomainHandler() {
    }

    public static boolean handle(HttpServletRequest request, HttpServletResponse response,
            CrossDomainProperties properties) throws IOException {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.getAllowedOrigins());
        configuration.setAllowedMethods(properties.getAllowedMethods());
        configuration.setAllowedHeaders(properties.getAllowedHeaders());
        configuration.setMaxAge(86400L);
        boolean accepted = PROCESSOR.processRequest(configuration, request, response);
        return !accepted || CorsUtils.isPreFlightRequest(request);
    }
}
