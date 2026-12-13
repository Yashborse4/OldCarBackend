package com.carselling.oldcar.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class IdempotencyFilterTest {

    private final IdempotencyFilter filter = new IdempotencyFilter();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        filter.shutdown();
    }

    @Test
    void postWithIdempotencyKey_cachesAndReplays2xxResponse() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", null, List.of()));

        AtomicInteger executions = new AtomicInteger();
        FilterChain chain = (req, res) -> {
            executions.incrementAndGet();
            HttpServletResponse httpRes = (HttpServletResponse) res;
            httpRes.setStatus(201);
            httpRes.setContentType("application/json");
            httpRes.getOutputStream().write("{\"id\":1}".getBytes(StandardCharsets.UTF_8));
        };

        MockHttpServletRequest req1 = new MockHttpServletRequest("POST", "/api/cars");
        req1.addHeader("Idempotency-Key", "abc-123");
        MockHttpServletResponse res1 = new MockHttpServletResponse();
        filter.doFilter(req1, res1, chain);

        MockHttpServletRequest req2 = new MockHttpServletRequest("POST", "/api/cars");
        req2.addHeader("Idempotency-Key", "abc-123");
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        filter.doFilter(req2, res2, chain);

        assertEquals(1, executions.get());
        assertEquals(201, res2.getStatus());
        assertEquals("{\"id\":1}", res2.getContentAsString());
        assertEquals("application/json", res2.getContentType());
    }

    @Test
    void postWithSameKeyDifferentUsers_isIsolated() throws Exception {
        AtomicInteger executions = new AtomicInteger();
        FilterChain chain = (req, res) -> {
            executions.incrementAndGet();
            ((HttpServletResponse) res).setStatus(200);
        };

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", null, List.of()));
        MockHttpServletRequest aliceReq = new MockHttpServletRequest("POST", "/api/cars");
        aliceReq.addHeader("Idempotency-Key", "shared-key");
        filter.doFilter(aliceReq, new MockHttpServletResponse(), chain);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("bob", null, List.of()));
        MockHttpServletRequest bobReq = new MockHttpServletRequest("POST", "/api/cars");
        bobReq.addHeader("Idempotency-Key", "shared-key");
        filter.doFilter(bobReq, new MockHttpServletResponse(), chain);

        assertEquals(2, executions.get());
    }

    @Test
    void shouldNotFilter_skipsAuthAndWebSocketPaths() {
        assertTrue(filter.shouldNotFilter(new MockHttpServletRequest("POST", "/api/auth/login")));
        assertTrue(filter.shouldNotFilter(new MockHttpServletRequest("POST", "/ws/chat")));
        assertFalse(filter.shouldNotFilter(new MockHttpServletRequest("POST", "/api/cars")));
    }

    @Test
    void getRequests_bypassCache() throws Exception {
        AtomicInteger executions = new AtomicInteger();
        FilterChain chain = (req, res) -> executions.incrementAndGet();

        MockHttpServletRequest req1 = new MockHttpServletRequest("GET", "/api/cars");
        req1.addHeader("Idempotency-Key", "k");
        filter.doFilter(req1, new MockHttpServletResponse(), chain);
        filter.doFilter(req1, new MockHttpServletResponse(), chain);

        assertEquals(2, executions.get());
    }
}
