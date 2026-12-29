package com.carselling.oldcar.controller;

import com.carselling.oldcar.annotation.RateLimit;
import com.carselling.oldcar.dto.common.ApiResponse;
import com.carselling.oldcar.dto.mobile.RegisterDeviceRequest;
import com.carselling.oldcar.dto.notification.NotificationItemDto;
import com.carselling.oldcar.dto.notification.NotificationSettingsDto;
import com.carselling.oldcar.security.UserPrincipal;
import com.carselling.oldcar.service.notification.NotificationService;
import com.carselling.oldcar.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller for Notification preferences and device management.
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Notifications", description = "Notification preferences and device management")
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * Register device for push notifications
     */
    @PostMapping("/devices/register")
    @PreAuthorize("isAuthenticated()") // Changed from hasRole('USER') to allow all authenticated
    @RateLimit(capacity = 5, refill = 1, refillPeriod = 1) // 5 per minute
    @Operation(summary = "Register device for push notifications")
    public ResponseEntity<ApiResponse<String>> registerDevice(
            @Valid @RequestBody RegisterDeviceRequest request,
            Authentication authentication) {

        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        Long userId = userPrincipal.getId();

        // Extract platform if available in request extended DTO, or query param, or
        // default
        // Assuming RegisterDeviceRequest might not have platform yet.
        // For now default to ANDROID if not present.
        String platform = "ANDROID";
        // If you update DTO later, use request.getPlatform()

        log.info("Registering device for user: {}, token: {}", userId, request.getDeviceToken());

        notificationService.registerToken(userId, request.getDeviceToken(), platform);

        return ResponseEntity.ok(ApiResponse.success("Device registered successfully"));
    }

    /**
     * New Endpoint: Register with explicit platform support
     */
    @PostMapping("/register-token")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Register device token with platform", description = "Register FCM token")
    public ResponseEntity<ApiResponse<Void>> registerTokenWithPlatform(
            @RequestParam String token,
            @RequestParam(defaultValue = "ANDROID") String platform) {

        Long userId = SecurityUtils.getCurrentUserId();
        notificationService.registerToken(userId, token, platform);

        return ResponseEntity.ok(ApiResponse.success("Device registered successfully", null));
    }

    /**
     * Unregister device from push notifications
     */
    @PostMapping("/devices/unregister")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Unregister device from push notifications")
    public ResponseEntity<ApiResponse<String>> unregisterDevice(
            @Valid @RequestBody RegisterDeviceRequest request,
            Authentication authentication) {

        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        Long userId = userPrincipal.getId();

        log.info("Unregistering device for user: {}, token: {}", userId, request.getDeviceToken());

        notificationService.unregisterToken(request.getDeviceToken());

        return ResponseEntity.ok(ApiResponse.success("Device unregistered successfully"));
    }

    /**
     * Get current user's notification settings
     */
    @GetMapping("/settings")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get notification settings", description = "Retrieve notification preferences for the current user")
    public ResponseEntity<ApiResponse<NotificationSettingsDto>> getSettings() {
        Long userId = SecurityUtils.getCurrentUserId();
        NotificationSettingsDto settings = notificationService.getSettings(userId);
        return ResponseEntity.ok(ApiResponse.success("Notification settings retrieved", settings));
    }

    /**
     * Update current user's notification settings
     */
    @PutMapping("/settings")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Update notification settings", description = "Save notification preferences for the current user")
    public ResponseEntity<ApiResponse<NotificationSettingsDto>> updateSettings(
            @RequestBody NotificationSettingsDto request) {
        Long userId = SecurityUtils.getCurrentUserId();
        NotificationSettingsDto updated = notificationService.updateSettings(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Notification settings saved", updated));
    }

    // --- History, Read Status, and Settings Endpoints ---

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get notification history", description = "Get paginated notifications for the current user")
    public ResponseEntity<ApiResponse<Page<NotificationItemDto>>> getNotifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "all") String filter) {
        Long userId = SecurityUtils.getCurrentUserId();
        Page<NotificationItemDto> notifications = notificationService.getNotifications(
                userId, filter, PageRequest.of(page, Math.min(size, 100)));
        return ResponseEntity.ok(ApiResponse.success("Notifications retrieved", notifications));
    }

    @PutMapping("/{id}/read")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Mark notification as read")
    public ResponseEntity<ApiResponse<Void>> markAsRead(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        notificationService.markAsRead(userId, id);
        return ResponseEntity.ok(ApiResponse.success("Notification marked as read", null));
    }

    @PutMapping("/read-all")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Mark all notifications as read")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> markAllAsRead() {
        Long userId = SecurityUtils.getCurrentUserId();
        int updated = notificationService.markAllAsRead(userId);
        return ResponseEntity.ok(ApiResponse.success("All notifications marked as read", Map.of("updated", updated)));
    }

    @GetMapping("/unread-count")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get unread notification count")
    public ResponseEntity<ApiResponse<Map<String, Long>>> getUnreadCount() {
        Long userId = SecurityUtils.getCurrentUserId();
        long count = notificationService.getUnreadCount(userId);
        return ResponseEntity.ok(ApiResponse.success("Unread notification count", Map.of("count", count)));
    }

    // --- Admin Endpoints for Testing ---

    @PostMapping("/test-send")
    @PreAuthorize("hasRole('ADMIN')")
    @RateLimit(capacity = 10, refill = 1, refillPeriod = 1) // 10 per second
    @Operation(summary = "Send test notification", description = "Send a test push notification to a specific user")
    public ResponseEntity<ApiResponse<Void>> sendTestNotification(
            @RequestParam Long userId,
            @RequestBody Map<String, String> payload,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {

        String title = payload.getOrDefault("title", "Test Notification");
        String body = payload.getOrDefault("body", "This is a test notification from Admin.");

        notificationService.queuePush(userId, title, body, payload, idempotencyKey);

        return ResponseEntity.ok(ApiResponse.success("Test notification sent", null));
    }

    @PostMapping("/broadcast")
    @PreAuthorize("hasRole('ADMIN')")
    @RateLimit(capacity = 1, refill = 1, refillPeriod = 1) // 1 broadcast per minute
    @Operation(summary = "Broadcast notification", description = "Send notification to ALL active users in background chunks")
    public ResponseEntity<ApiResponse<Void>> broadcastNotification(
            @RequestBody Map<String, String> payload) {

        String title = payload.getOrDefault("title", "Broadcast");
        String body = payload.getOrDefault("body", "Message to all users");

        notificationService.sendToAll(title, body, payload);

        return ResponseEntity.accepted().body(ApiResponse.success("Broadcast dispatched to background queue", null));
    }
}
