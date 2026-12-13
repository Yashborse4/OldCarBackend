package com.carselling.oldcar.service.auth;

import com.carselling.oldcar.exception.RateLimitExceededException;
import com.carselling.oldcar.model.Otp;
import com.carselling.oldcar.model.OtpPurpose;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.repository.OtpRepository;
import com.carselling.oldcar.repository.UserRepository;
import com.carselling.oldcar.service.mail.EmailService;
import com.carselling.oldcar.service.mail.MobileOtpService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    @Mock
    private OtpRepository otpRepository;
    @Mock
    private EmailService emailService;
    @Mock
    private MobileOtpService mobileOtpService;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private OtpService otpService;

    @Test
    void generateAndSendOtp_enforcesCooldown() {
        User user = new User();
        user.setEmail("a@b.com");
        Otp recent = Otp.builder().email("a@b.com").createdAt(LocalDateTime.now().minusSeconds(10)).build();

        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.of(user));
        when(otpRepository.findTopByEmailAndPurposeOrderByCreatedAtDesc("a@b.com", OtpPurpose.EMAIL_VERIFICATION.name()))
                .thenReturn(Optional.of(recent));

        assertThrows(RateLimitExceededException.class,
                () -> otpService.generateAndSendOtp("a@b.com", OtpPurpose.EMAIL_VERIFICATION));
        verify(otpRepository, never()).save(any());
    }

    @Test
    void generateAndSendOtp_enforcesHourlyLimit() {
        User user = new User();
        user.setEmail("a@b.com");
        when(userRepository.findByEmail("a@b.com")).thenReturn(Optional.of(user));
        when(otpRepository.findTopByEmailAndPurposeOrderByCreatedAtDesc(eq("a@b.com"), anyString()))
                .thenReturn(Optional.empty());
        when(otpRepository.countByEmailAndPurposeAndCreatedAtAfter(eq("a@b.com"), anyString(), any()))
                .thenReturn(5L);

        assertThrows(RateLimitExceededException.class,
                () -> otpService.generateAndSendOtp("a@b.com", OtpPurpose.EMAIL_VERIFICATION));
    }
}
