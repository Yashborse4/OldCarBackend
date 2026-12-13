package com.carselling.oldcar.service;

import com.carselling.oldcar.model.DistributedCacheEntry;
import com.carselling.oldcar.repository.DistributedCacheRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DistributedFallbackCacheServiceTest {

    @Mock
    private DistributedCacheRepository cacheRepository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private DistributedFallbackCacheService cacheService;

    @Test
    void get_doesNotWriteOnCacheHit() {
        DistributedCacheEntry entry = DistributedCacheEntry.builder()
                .key("k1")
                .valuePayload("v1")
                .expiryTime(LocalDateTime.now().plusMinutes(10))
                .build();
        when(cacheRepository.findById("k1")).thenReturn(Optional.of(entry));

        assertEquals("v1", cacheService.get("k1"));
        verify(cacheRepository, never()).save(any());
        verify(cacheRepository, never()).delete(any());
    }

    @Test
    void putIfAbsent_returnsFalseWhenActiveEntryExists() {
        DistributedCacheEntry existing = DistributedCacheEntry.builder()
                .key("lock:1")
                .valuePayload("PROCESSING")
                .expiryTime(LocalDateTime.now().plusMinutes(5))
                .build();
        when(cacheRepository.findByKeyForUpdate("lock:1")).thenReturn(Optional.of(existing));

        assertFalse(cacheService.putIfAbsent("lock:1", "PROCESSING", 10));
        verify(cacheRepository, never()).saveAndFlush(any());
    }

    @Test
    void putIfAbsent_insertsWhenAbsentOrExpired() {
        when(cacheRepository.findByKeyForUpdate("lock:2")).thenReturn(Optional.empty());

        assertTrue(cacheService.putIfAbsent("lock:2", "PROCESSING", 10));
        verify(cacheRepository).saveAndFlush(any(DistributedCacheEntry.class));
    }

    @Test
    void remove_isNoOpWhenKeyMissing() {
        when(cacheRepository.findById("missing")).thenReturn(Optional.empty());
        assertDoesNotThrow(() -> cacheService.remove("missing"));
        verify(cacheRepository, never()).delete(any());
    }
}
