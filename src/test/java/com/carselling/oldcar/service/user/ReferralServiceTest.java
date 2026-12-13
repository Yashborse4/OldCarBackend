package com.carselling.oldcar.service.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class ReferralServiceTest {

    private ReferralService referralService;

    @BeforeEach
    void setUp() {
        referralService = new ReferralService();
        ReflectionTestUtils.setField(referralService, "secretKey", "test-secret-key-for-hmac-sha256");
    }

    @Test
    void generateAndValidate_validTokenReturnsReferrerId() {
        String token = referralService.generateReferralToken(100L, 42L);
        assertEquals(42L, referralService.validateReferral(100L, token, 7L, 99L));
    }

    @Test
    void validateReferral_rejectsWrongCarTamperedAndSelfReferral() {
        String token = referralService.generateReferralToken(100L, 42L);

        assertNull(referralService.validateReferral(101L, token, 7L, 99L));
        assertNull(referralService.validateReferral(100L, token + "tampered", 7L, 99L));
        assertNull(referralService.validateReferral(100L, token, 42L, 99L));
        assertNull(referralService.validateReferral(100L, "invalid-format", 7L, 99L));
        assertNull(referralService.validateReferral(100L, "  ", 7L, 99L));
    }
}
