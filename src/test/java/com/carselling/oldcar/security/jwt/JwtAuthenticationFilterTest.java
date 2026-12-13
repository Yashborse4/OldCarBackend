package com.carselling.oldcar.security.jwt;

import com.carselling.oldcar.security.CustomUserDetailsService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtAuthenticationFilterTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validToken_populatesSecurityContext() throws Exception {
        JwtTokenProvider tokenProvider = mock(JwtTokenProvider.class);
        CustomUserDetailsService uds = mock(CustomUserDetailsService.class);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(tokenProvider, uds);

        UserDetails details = new User("alice", "pw", List.of());
        when(tokenProvider.validateAccessToken("good-token")).thenReturn(true);
        when(tokenProvider.getUsernameFromToken("good-token")).thenReturn("alice");
        when(tokenProvider.isTokenBlacklisted("good-token")).thenReturn(false);
        when(uds.loadUserByUsername("alice")).thenReturn(details);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/cars");
        request.addHeader("Authorization", "Bearer good-token");
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals("alice", SecurityContextHolder.getContext().getAuthentication().getName());
        verify(chain).doFilter(any(), any());
    }

    @Test
    void blacklistedToken_doesNotAuthenticate() throws Exception {
        JwtTokenProvider tokenProvider = mock(JwtTokenProvider.class);
        CustomUserDetailsService uds = mock(CustomUserDetailsService.class);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(tokenProvider, uds);

        UserDetails details = new User("alice", "pw", List.of());
        when(tokenProvider.validateAccessToken("revoked")).thenReturn(true);
        when(tokenProvider.getUsernameFromToken("revoked")).thenReturn("alice");
        when(tokenProvider.isTokenBlacklisted("revoked")).thenReturn(true);
        when(uds.loadUserByUsername("alice")).thenReturn(details);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/cars");
        request.addHeader("Authorization", "Bearer revoked");
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(any(), any());
    }
}
