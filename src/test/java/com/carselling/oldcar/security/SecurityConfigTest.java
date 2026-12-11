package com.carselling.oldcar.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigTest {

    @Test
    void cors_rejectsWildcardWithCredentials() {
        SecurityConfig config = new SecurityConfig();
        ReflectionTestUtils.setField(config, "corsAllowedOrigins", "*");
        ReflectionTestUtils.setField(config, "corsAllowCredentials", true);

        assertThrows(IllegalStateException.class, config::corsConfigurationSource);
    }

    @Test
    void cors_blankOriginsDoesNotFallbackToWildcard() {
        SecurityConfig config = new SecurityConfig();
        ReflectionTestUtils.setField(config, "corsAllowedOrigins", "   ");
        ReflectionTestUtils.setField(config, "corsAllowCredentials", true);
        ReflectionTestUtils.setField(config, "corsAllowedMethods", "GET,POST");
        ReflectionTestUtils.setField(config, "corsAllowedHeaders", "Authorization");
        ReflectionTestUtils.setField(config, "corsMaxAge", 3600L);

        CorsConfigurationSource source = config.corsConfigurationSource();
        CorsConfiguration cors = source.getCorsConfiguration(new MockHttpServletRequest("GET", "/api/cars"));
        assertNotNull(cors);
        assertEquals(List.of(), cors.getAllowedOriginPatterns());
    }
}
