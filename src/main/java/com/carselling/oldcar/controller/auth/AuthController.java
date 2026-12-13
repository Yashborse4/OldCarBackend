package com.carselling.oldcar.controller.auth;

import com.carselling.oldcar.dto.auth.*;
import com.carselling.oldcar.model.OtpPurpose;
import com.carselling.oldcar.dto.common.ApiResponse;
import com.carselling.oldcar.service.auth.AuthService;
import com.carselling.oldcar.annotation.RateLimit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Authentication Controller - Aligned with API Requirements
 * Handles user authentication with device tracking, enhanced responses, and
 * validation
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
@io.swagger.v3.oas.annotations.tags.Tag(name = "Authentication", description = "Authentication and Account Security")
public class AuthController {

        private final AuthService authService;

        /**
         * User Registration
         * POST /api/auth/register
         */
        @PostMapping("/register")
        @RateLimit(capacity = 5, refill = 1, refillPeriod = 1, priority = "CRITICAL")
        @io.swagger.v3.oas.annotations.Operation(summary = "Register user", description = "Register a new user account")
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "User registered successfully"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request data or validation error"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Username or email already exists")
        })
        public ResponseEntity<ApiResponse<JwtAuthResponse>> register(
                        @Valid @RequestBody RegisterRequest request) {

                log.info("User registration request for username: {}", request.getUsername());

                JwtAuthResponse response = authService.registerUser(request);

                return ResponseEntity.status(HttpStatus.CREATED).body(
                                ApiResponse.success(
                                                "User registered successfully",
                                                "Account created successfully. Please verify your email.",
                                                response));
        }

        /**
         * User Login with Device Info
         * POST /api/auth/login
         */
        @PostMapping("/login")
        @RateLimit(capacity = 5, refill = 1, refillPeriod = 1, priority = "CRITICAL")
        @io.swagger.v3.oas.annotations.Operation(summary = "Login user", description = "Authenticate user and return JWT tokens")
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Login successful"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request data"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Invalid credentials or email not verified")
        })
        public ResponseEntity<ApiResponse<JwtAuthResponse>> login(
                        @Valid @RequestBody LoginRequest request) {

                log.debug("Login attempt for user: {}", request.getUsernameOrEmail());

                JwtAuthResponse authResponse = authService.loginUser(request);

                return ResponseEntity.ok(ApiResponse.success(
                                "Login successful",
                                "Authentication completed successfully",
                                authResponse));
        }

        /**
         * User Login with Google
         * POST /api/auth/google
         */
        @PostMapping("/google")
        @RateLimit(capacity = 5, refill = 1, refillPeriod = 1, priority = "CRITICAL")
        @io.swagger.v3.oas.annotations.Operation(summary = "Login with Google", description = "Authenticate user using Google ID token")
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Login successful"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid request data"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Invalid Google ID Token")
        })
        public ResponseEntity<ApiResponse<JwtAuthResponse>> googleLogin(
                        @Valid @RequestBody GoogleLoginRequest request) {

                log.info("Google login attempt");

                JwtAuthResponse authResponse = authService.loginWithGoogle(request);

                return ResponseEntity.ok(ApiResponse.success(
                                "Google login successful",
                                "Authentication completed successfully via Google",
                                authResponse));
        }

        /**
         * Token Refresh
         * POST /api/auth/refresh-token
         */
        @PostMapping("/refresh-token")
        @RateLimit(capacity = 10, refill = 5, refillPeriod = 1, priority = "CRITICAL")
        @io.swagger.v3.oas.annotations.Operation(summary = "Refresh token", description = "Get a new access token using a refresh token")
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Token refreshed successfully"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid or missing refresh token"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Refresh token expired or revoked")
        })
        public ResponseEntity<ApiResponse<JwtAuthResponse>> refreshToken(
                        @Valid @RequestBody RefreshTokenRequest request) {

                log.info("Token refresh request");

                JwtAuthResponse authResponse = authService.refreshToken(request);

                return ResponseEntity.ok(ApiResponse.success(
                                "Token refreshed successfully",
                                "New access and refresh tokens have been generated",
                                authResponse));
        }

        /**
         * Token Validation
         * POST /api/auth/validate-token
         */
        @PostMapping("/validate-token")
        @io.swagger.v3.oas.annotations.Operation(summary = "Validate token", description = "Check if the provided access token is valid")
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Token is valid"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Token is invalid or expired")
        })
        public ResponseEntity<ApiResponse<TokenValidationResponse>> validateToken(
                        HttpServletRequest request) {

                String token = extractTokenFromRequest(request);
                if (!StringUtils.hasText(token)) {
                        throw new IllegalArgumentException("No token provided in Authorization header");
                }

                TokenValidationResponse validationResult = authService.validateToken(token);

                if (validationResult.isValid()) {
                        return ResponseEntity.ok(ApiResponse.success(
                                        "Token validation completed",
                                        "Token is valid and active",
                                        validationResult));
                } else {
                        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                                        .body(ApiResponse.error(
                                                        "Token validation failed",
                                                        "Token is invalid or expired"));
                }
        }

        /**
         * Check if email exists for password reset
         * POST /api/auth/password/forgot/check-email
         */
        @PostMapping("/password/forgot/check-email")
        @RateLimit(capacity = 10, refill = 1, refillPeriod = 60)
        public ResponseEntity<ApiResponse<Map<String, Boolean>>> checkEmailForPasswordReset(
                        @RequestBody Map<String, String> request) {

                String email = request.get("email");
                if (!StringUtils.hasText(email)) {
                        throw new IllegalArgumentException("Email is required");
                }

                log.info("Checking email for password reset: {}", email);

                boolean exists = !authService.isEmailAvailable(email);
                Map<String, Boolean> result = Map.of("exists", exists);

                return ResponseEntity.ok(ApiResponse.success(
                                "Email check completed",
                                exists ? "Email found in system" : "Email not registered",
                                result));
        }

        /**
         * Reset Password - Confirm with OTP
         * POST /api/auth/password/reset
         */
        @PostMapping("/password/reset")
        @RateLimit(capacity = 5, refill = 1, refillPeriod = 1, priority = "CRITICAL")
        @io.swagger.v3.oas.annotations.Operation(summary = "Reset password", description = "Reset user password using OTP")
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Password reset successful"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid OTP or request data"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "User not found")
        })
        public ResponseEntity<ApiResponse<Object>> resetPassword(
                        @Valid @RequestBody ResetPasswordRequest request) {

                log.info("Password reset request for username: {}", request.getUsername());

                authService.resetPassword(request);

                return ResponseEntity.ok(ApiResponse.success(
                                "Password reset successful",
                                "Your password has been reset successfully. You can now login with your new password."));
        }

        /**
         * Change password for authenticated user
         * POST /api/auth/change-password
         */
        @PostMapping("/change-password")
        @org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()")
        @RateLimit(capacity = 5, refill = 1, refillPeriod = 1, priority = "CRITICAL")
        @io.swagger.v3.oas.annotations.Operation(summary = "Change password", description = "Change password for the currently authenticated user")
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Password changed successfully"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid password format or same as current password"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Unauthorized or incorrect current password")
        })
        public ResponseEntity<ApiResponse<java.util.Map<String, String>>> changePassword(
                        @Valid @RequestBody ChangePasswordRequest request) {

                Long userId = com.carselling.oldcar.util.SecurityUtils.getCurrentUserId();
                authService.changePassword(userId, request);

                return ResponseEntity.ok(ApiResponse.success(
                                "Password changed successfully",
                                "Your password has been updated. Please log in again on other devices.",
                                java.util.Map.of("message", "Password changed successfully")));
        }

        /**
         * Send OTP
         * POST /api/auth/otp/send
         */
        @PostMapping("/otp/send")
        @RateLimit(capacity = 3, refill = 1, refillPeriod = 5)
        public ResponseEntity<ApiResponse<String>> sendOtp(@Valid @RequestBody SendOtpRequest request) {

                log.info("Request to send OTP for purpose: {}", request.getPurpose());

                OtpPurpose purpose = request.getPurpose();
                if (purpose == null) {
                        throw new IllegalArgumentException("OTP purpose is required");
                }

                switch (purpose) {
                        case EMAIL_VERIFICATION -> authService.requestEmailVerificationOtp(request.getEmail());
                        case LOGIN -> authService.requestLoginOtp(request.getEmail());
                        case PASSWORD_RESET -> {
                                if (request.getEmail() == null || request.getEmail().trim().isEmpty()) {
                                        throw new IllegalArgumentException("Email is required for password reset");
                                }
                                ForgotPasswordRequest forgotRequest = new ForgotPasswordRequest();
                                forgotRequest.setUsername(request.getEmail());
                                authService.forgotPassword(forgotRequest);
                        }
                        default -> {
                                throw new IllegalArgumentException("Purpose " + purpose + " is not supported");
                        }
                }

                return ResponseEntity.ok(ApiResponse.success(
                                "OTP sent successfully",
                                "Please check your email for the verification code"));
        }

        /**
         * Logout
         * POST /api/auth/logout
         */
        @PostMapping("/logout")
        @io.swagger.v3.oas.annotations.Operation(summary = "Logout user", description = "Invalidate the current session/token")
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Logout successful")
        })
        public ResponseEntity<ApiResponse<Object>> logout(HttpServletRequest request) {

                String token = extractTokenFromRequest(request);
                log.info("Logout request");

                if (StringUtils.hasText(token)) {
                        authService.logout(token);
                }

                return ResponseEntity.ok(ApiResponse.success(
                                "Logout successful",
                                "You have been logged out successfully."));
        }

        /**
         * Check Username Availability
         * GET /api/auth/check-username/{username}
         */
        @GetMapping("/check-username/{username}")
        @RateLimit(capacity = 20, refill = 5, refillPeriod = 60)
        public ResponseEntity<ApiResponse<Map<String, Boolean>>> checkUsernameAvailability(
                        @PathVariable String username) {

                log.info("Checking username availability: {}", username);

                boolean isAvailable = authService.isUsernameAvailable(username);
                Map<String, Boolean> result = Map.of("available", isAvailable);

                return ResponseEntity.ok(ApiResponse.success(
                                "Username availability checked",
                                isAvailable ? "Username is available" : "Username is already taken",
                                result));
        }

        /**
         * Check Email Availability
         * GET /api/auth/check-email/{email}
         */
        @GetMapping("/check-email/{email}")
        @RateLimit(capacity = 20, refill = 5, refillPeriod = 60)
        public ResponseEntity<ApiResponse<Map<String, Boolean>>> checkEmailAvailability(
                        @PathVariable String email) {

                log.info("Checking email availability: {}", email);

                boolean isAvailable = authService.isEmailAvailable(email);
                Map<String, Boolean> result = Map.of("available", isAvailable);

                return ResponseEntity.ok(ApiResponse.success(
                                "Email availability checked",
                                isAvailable ? "Email is available" : "Email is already registered",
                                result));
        }

        /**
         * Request Email Verification OTP
         * POST /api/auth/email/verify/request
         */
        @PostMapping("/login/otp/request")
        @RateLimit(capacity = 5, refill = 1, refillPeriod = 5)
        public ResponseEntity<ApiResponse<String>> requestLoginOtp(@Valid @RequestBody SendOtpRequest request) {
                String email = request.getEmail();
                if (!StringUtils.hasText(email)) {
                        throw new IllegalArgumentException("Email is required");
                }

                authService.requestLoginOtp(email);

                return ResponseEntity.ok(ApiResponse.success(
                                "Login OTP sent successfully",
                                "Please check your email for the login verification code"));
        }

        /**
         * Confirm Email Verification with OTP
         * POST /api/auth/email/verify/confirm
         */
        @PostMapping("/email/verify/confirm")
        @RateLimit(capacity = 5, refill = 1, refillPeriod = 1, priority = "CRITICAL")
        public ResponseEntity<ApiResponse<JwtAuthResponse>> confirmEmailVerification(
                        @RequestBody ConfirmEmailVerificationRequest request) {

                String email = request.getEmail();
                String otp = request.getOtp();

                if (!StringUtils.hasText(email) || !StringUtils.hasText(otp)) {
                        throw new IllegalArgumentException("Email and OTP are required");
                }

                JwtAuthResponse authResponse = authService.verifyEmailOtp(email, otp);

                return ResponseEntity.ok(ApiResponse.success(
                                "Email verified successfully",
                                "You have been logged in automatically.",
                                authResponse));
        }

        /**
         * Confirm Login with OTP
         * POST /api/auth/login/otp/confirm
         */
        @PostMapping("/login/otp/confirm")
        @RateLimit(capacity = 5, refill = 1, refillPeriod = 1, priority = "CRITICAL")
        public ResponseEntity<ApiResponse<JwtAuthResponse>> confirmLoginOtp(
                        @Valid @RequestBody ConfirmLoginOtpRequest request) {

                String email = request.getEmail();
                String otp = request.getOtp();

                if (!StringUtils.hasText(email) || !StringUtils.hasText(otp)) {
                        throw new IllegalArgumentException("Email and OTP are required");
                }

                JwtAuthResponse response = authService.loginWithOtp(email, otp);

                return ResponseEntity.ok(ApiResponse.success(
                                "Login successful",
                                "Authentication completed successfully",
                                response));
        }

        /**
         * Extract JWT token from Authorization header
         */
        private String extractTokenFromRequest(HttpServletRequest request) {
                if (request == null) {
                        return null;
                }
                String bearerToken = request.getHeader("Authorization");
                if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
                        return bearerToken.substring(7);
                }
                return null;
        }
}
