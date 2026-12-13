package com.carselling.oldcar.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitingServiceTest {

    private final RateLimitingConfig.RoleLimitsConfig limits =
            new RateLimitingConfig.RoleLimitsConfig(100, 100, 50, 50, 10, 10, 5, 5);

    @Test
    void localBucket4j_enforcesTokenCountAndBlocksWhenExhausted() {
        RateLimitingConfig.LocalBucket4jRateLimitService service =
                new RateLimitingConfig.LocalBucket4jRateLimitService(limits, 3, 1, true);

        assertTrue(service.allow("user:1", 2).allowed());
        assertFalse(service.allow("user:1", 2).allowed());
        assertTrue(service.allow("user:1", 1).allowed());
        assertFalse(service.allow("user:1", 1).allowed());
    }

    @Test
    void localBucket4j_alwaysAllowsWhenDisabled() {
        RateLimitingConfig.LocalBucket4jRateLimitService service =
                new RateLimitingConfig.LocalBucket4jRateLimitService(limits, 1, 1, false);

        assertTrue(service.allow("user:2", 100).allowed());
    }
}
