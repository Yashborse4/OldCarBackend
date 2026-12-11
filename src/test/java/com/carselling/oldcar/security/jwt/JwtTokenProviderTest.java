package com.carselling.oldcar.security.jwt;

import com.carselling.oldcar.model.Role;
import com.carselling.oldcar.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {

    private JwtTokenProvider tokenProvider;

    @BeforeEach
    void setUp() {
        tokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(tokenProvider, "jwtSecret",
                "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");
        ReflectionTestUtils.setField(tokenProvider, "jwtExpirationMs", 900_000L);
        ReflectionTestUtils.setField(tokenProvider, "refreshTokenExpirationMs", 604_800_000L);
        tokenProvider.init();
    }

    @Test
    void generateAndValidateAccessToken() {
        User user = new User();
        user.setId(42L);
        user.setUsername("alice");
        user.setEmail("alice@example.com");
        user.setRole(Role.DEALER);

        String token = tokenProvider.generateAccessToken(user);
        assertTrue(tokenProvider.validateAccessToken(token));
        assertEquals("alice", tokenProvider.getUsernameFromToken(token));
        assertEquals(42L, tokenProvider.getUserIdFromToken(token));
        assertTrue(tokenProvider.getAuthoritiesFromToken(token).contains("ROLE_DEALER"));
    }

    @Test
    void invalidToken_failsClosedWithEmptyAuthorities() {
        assertFalse(tokenProvider.validateToken("not-a-jwt"));
        assertNull(tokenProvider.getUsernameFromToken("not-a-jwt"));
        assertNull(tokenProvider.getUserIdFromToken("not-a-jwt"));
        assertEquals(List.of(), tokenProvider.getAuthoritiesFromToken("not-a-jwt"));
    }
}
