package com.carselling.oldcar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock
    private ObjectProvider<RedisTemplate<String, String>> redisTemplateProvider;

    @Mock
    private DistributedFallbackCacheService distributedFallbackCacheService;

    @InjectMocks
    private IdempotencyService idempotencyService;

    @Test
    void lock_usesAtomicPutIfAbsentWhenRedisDisabled() {
        ReflectionTestUtils.setField(idempotencyService, "redisEnabled", false);
        when(distributedFallbackCacheService.putIfAbsent(eq("idempotency:req-1"), eq("PROCESSING"), anyLong()))
                .thenReturn(true)
                .thenReturn(false);

        assertTrue(idempotencyService.lock("req-1"));
        assertFalse(idempotencyService.lock("req-1"));
        verify(distributedFallbackCacheService, never()).get(anyString());
    }
}
