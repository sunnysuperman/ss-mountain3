package com.sunnysuperman.mountain.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.sunnysuperman.mountain.web.crossdomain.CrossDomainProperties;

class CrossDomainHandlerTest {
    private static final String TRUSTED_ORIGIN = "https://app.example.com";
    private static final String ALLOW_ORIGIN = "Access-Control-Allow-Origin";

    @Test
    void onlyAllowsConfiguredOrigins() throws IOException {
        MockHttpServletRequest request = request("GET", TRUSTED_ORIGIN);
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertFalse(CrossDomainHandler.handle(request, response, properties()));
        assertEquals(TRUSTED_ORIGIN, response.getHeader(ALLOW_ORIGIN));
        assertNull(response.getHeader("Access-Control-Allow-Credentials"));
    }

    @Test
    void rejectsUntrustedOriginsAndAnEmptyAllowList() throws IOException {
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertTrue(CrossDomainHandler.handle(request("GET", "https://untrusted.example.com"), response, properties()));
        assertEquals(403, response.getStatus());
        assertNull(response.getHeader(ALLOW_ORIGIN));

        MockHttpServletResponse emptyResponse = new MockHttpServletResponse();
        assertTrue(
                CrossDomainHandler.handle(request("GET", TRUSTED_ORIGIN), emptyResponse, new CrossDomainProperties()));
        assertEquals(403, emptyResponse.getStatus());
    }

    @Test
    void handlesPreflightOnlyForAllowedMethodsAndHeaders() throws IOException {
        MockHttpServletRequest request = request("OPTIONS", TRUSTED_ORIGIN);
        request.addHeader("Access-Control-Request-Method", "POST");
        request.addHeader("Access-Control-Request-Headers", "Authorization, Content-Type");
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertTrue(CrossDomainHandler.handle(request, response, properties()));
        assertEquals(200, response.getStatus());
        assertEquals(TRUSTED_ORIGIN, response.getHeader(ALLOW_ORIGIN));

        request.removeHeader("Access-Control-Request-Method");
        request.addHeader("Access-Control-Request-Method", "TRACE");
        MockHttpServletResponse rejected = new MockHttpServletResponse();
        assertTrue(CrossDomainHandler.handle(request, rejected, properties()));
        assertEquals(403, rejected.getStatus());
    }

    @Test
    void rejectsWildcardConfiguration() {
        CrossDomainProperties properties = new CrossDomainProperties();
        List<String> origins = List.of("*");
        assertThrows(IllegalArgumentException.class, () -> properties.setAllowedOrigins(origins));
    }

    private static CrossDomainProperties properties() {
        CrossDomainProperties properties = new CrossDomainProperties();
        properties.setAllowedOrigins(List.of(TRUSTED_ORIGIN));
        return properties;
    }

    private static MockHttpServletRequest request(String method, String origin) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/resource");
        request.setServerName("api.example.com");
        request.addHeader("Origin", origin);
        return request;
    }
}
