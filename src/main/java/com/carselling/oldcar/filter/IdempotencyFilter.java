package com.carselling.oldcar.filter;

import jakarta.annotation.PreDestroy;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Prevents duplicate processing of state-changing requests (POST, PUT, PATCH)
 * carrying an Idempotency-Key header.
 */
@Component
@Slf4j
public class IdempotencyFilter extends OncePerRequestFilter {

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final int MAX_CACHE_ENTRIES = 10_000;
    private static final long TTL_MILLIS = TimeUnit.HOURS.toMillis(24);

    private final Map<String, CachedResponse> cache = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanupScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "idempotency-cleanup");
        t.setDaemon(true);
        return t;
    });

    public IdempotencyFilter() {
        cleanupScheduler.scheduleAtFixedRate(this::cleanupExpiredKeys, 1, 1, TimeUnit.MINUTES);
    }

    @PreDestroy
    public void shutdown() {
        cleanupScheduler.shutdownNow();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String method = request.getMethod();
        if (!"POST".equalsIgnoreCase(method) && !"PUT".equalsIgnoreCase(method) && !"PATCH".equalsIgnoreCase(method)) {
            filterChain.doFilter(request, response);
            return;
        }

        String idempotencyKey = request.getHeader(IDEMPOTENCY_HEADER);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        String scopedKey = buildScopedKey(method, request.getRequestURI(), idempotencyKey);
        CachedResponse cachedResponse = cache.get(scopedKey);
        if (cachedResponse != null) {
            if (cachedResponse.expiry() > System.currentTimeMillis()) {
                log.debug("Returning cached response for Idempotency-Key: {}", idempotencyKey);
                returnCachedResponse(response, cachedResponse);
                return;
            }
            cache.remove(scopedKey, cachedResponse);
        }

        ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);

        try {
            filterChain.doFilter(request, responseWrapper);
        } finally {
            int status = responseWrapper.getStatus();
            if (status >= 200 && status < 300) {
                if (cache.size() >= MAX_CACHE_ENTRIES) {
                    cleanupExpiredKeys();
                }
                if (cache.size() < MAX_CACHE_ENTRIES) {
                    byte[] responseBody = responseWrapper.getContentAsByteArray();
                    String contentType = responseWrapper.getContentType();
                    cache.put(scopedKey, new CachedResponse(
                            status,
                            contentType != null ? contentType : "application/json",
                            responseBody,
                            System.currentTimeMillis() + TTL_MILLIS));
                }
            }
            responseWrapper.copyBodyToResponse();
        }
    }

    private String buildScopedKey(String method, String uri, String idempotencyKey) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String principal = (auth != null && auth.isAuthenticated() && auth.getName() != null)
                ? auth.getName()
                : "anonymous";
        return principal + ":" + method.toUpperCase() + ":" + uri + ":" + idempotencyKey;
    }

    private void returnCachedResponse(HttpServletResponse response, CachedResponse cachedResponse) throws IOException {
        response.setStatus(cachedResponse.status());
        response.setContentType(cachedResponse.contentType());
        response.getOutputStream().write(cachedResponse.body());
    }

    private void cleanupExpiredKeys() {
        long now = System.currentTimeMillis();
        cache.entrySet().removeIf(entry -> entry.getValue().expiry() <= now);
    }

    private record CachedResponse(int status, String contentType, byte[] body, long expiry) {
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/api/auth/") || path.startsWith("/ws");
    }
}
