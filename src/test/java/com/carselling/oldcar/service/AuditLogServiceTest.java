package com.carselling.oldcar.service;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class AuditLogServiceTest {

    @Test
    void logAuthenticationEvent_tracksFailuresAndResetsOnSuccess() {
        AuditLogService service = new AuditLogService();

        service.logAuthenticationEvent("alice", "LOGIN", "127.0.0.1", "ua", false, "bad pw");
        service.logAuthenticationEvent("alice", "LOGIN", "127.0.0.1", "ua", false, "bad pw");

        @SuppressWarnings("unchecked")
        Map<String, AtomicLong> attempts = (Map<String, AtomicLong>) ReflectionTestUtils.getField(service, "failedLoginAttempts");
        assertNotNull(attempts);
        assertEquals(2L, attempts.get("127.0.0.1:alice").get());

        service.logAuthenticationEvent("alice", "LOGIN", "127.0.0.1", "ua", true, "ok");
        assertNull(attempts.get("127.0.0.1:alice"));
    }

    @Test
    void cleanupStaleLoginAttempts_removesEntriesOlderThanOneHour() {
        AuditLogService service = new AuditLogService();
        service.logAuthenticationEvent("bob", "LOGIN", "10.0.0.1", "ua", false, "bad pw");

        @SuppressWarnings("unchecked")
        Map<String, java.time.LocalDateTime> lastFailed = (Map<String, java.time.LocalDateTime>) ReflectionTestUtils
                .getField(service, "lastFailedAttempt");
        @SuppressWarnings("unchecked")
        Map<String, AtomicLong> attempts = (Map<String, AtomicLong>) ReflectionTestUtils
                .getField(service, "failedLoginAttempts");
        assertNotNull(lastFailed);
        assertNotNull(attempts);

        lastFailed.put("10.0.0.1:bob", java.time.LocalDateTime.now().minusHours(2));
        service.cleanupStaleLoginAttempts();

        assertFalse(lastFailed.containsKey("10.0.0.1:bob"));
        assertFalse(attempts.containsKey("10.0.0.1:bob"));
    }
}
