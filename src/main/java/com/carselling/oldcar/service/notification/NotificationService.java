package com.carselling.oldcar.service.notification;

import com.carselling.oldcar.model.NotificationQueue;
import com.carselling.oldcar.repository.NotificationQueueRepository;
import com.carselling.oldcar.service.IdempotencyService;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.carselling.oldcar.dto.notification.NotificationItemDto;
import com.carselling.oldcar.dto.notification.NotificationSettingsDto;
import com.carselling.oldcar.event.NotificationEvent;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.model.UserDeviceToken;
import com.carselling.oldcar.model.UserNotificationSettings;
import com.carselling.oldcar.repository.UserDeviceTokenRepository;
import com.carselling.oldcar.repository.UserNotificationSettingsRepository;
import com.carselling.oldcar.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.google.firebase.messaging.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Service to handle sending notifications (Email, Push, etc.)
 * Uses ApplicationEventPublisher to publish events for async processing.
 * Also handles Direct FCM Push Notifications.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final ApplicationEventPublisher eventPublisher;
    private final UserRepository userRepository;
    private final UserDeviceTokenRepository tokenRepository;
    private final IdempotencyService idempotencyService;
    private final NotificationQueueRepository queueRepository;
    private final UserNotificationSettingsRepository settingsRepository;
    private final ObjectMapper objectMapper;

    /**
     * Register a device token for Push Notifications (Multi-device support)
     */
    @Transactional
    public void registerToken(Long userId, String token, String platformStr) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Normalize platform
        UserDeviceToken.Platform platform = UserDeviceToken.Platform.ANDROID;
        if (platformStr != null && !platformStr.isBlank()) {
            try {
                platform = UserDeviceToken.Platform.valueOf(platformStr.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
                platform = UserDeviceToken.Platform.ANDROID; // Default
            }
        }

        // Check if token exists
        Optional<UserDeviceToken> existingToken = tokenRepository.findByToken(token);

        if (existingToken.isPresent()) {
            UserDeviceToken t = existingToken.get();
            // If user changed, update owner
            if (!t.getUser().getId().equals(userId)) {
                t.setUser(user);
            }
            t.setPlatform(platform);
            t.setUpdatedAt(LocalDateTime.now());
            tokenRepository.save(t);
        } else {
            UserDeviceToken newToken = UserDeviceToken.builder()
                    .user(user)
                    .token(token)
                    .platform(platform)
                    .build();
            tokenRepository.save(newToken);
        }

        // Backwards compatibility: Update User entity's single token field just in case
        user.setFcmToken(token);
        userRepository.save(user); // Optimization: Could be removed if single token isn't used

        log.info("Registered FCM token for user {}", userId);
    }

    /**
     * Legacy method: Register single device (Delegates to new method)
     */
    public void registerDevice(Long userId, String deviceToken) {
        registerToken(userId, deviceToken, "ANDROID");
    }

    /**
     * Unregister device token
     */
    @Transactional
    public void unregisterToken(String token) {
        tokenRepository.findByToken(token).ifPresent(tokenRepository::delete);
        log.info("Unregistered FCM token");
    }

    /**
     * Legacy method: Unregister single device
     */
    public void unregisterDevice(Long userId, String deviceToken) {
        unregisterToken(deviceToken);
        // Clean up legacy field
        userRepository.findById(userId).ifPresent(user -> {
            if (deviceToken != null && deviceToken.equals(user.getFcmToken())) {
                user.setFcmToken(null);
                userRepository.save(user);
            }
        });
    }

    /**
     * Send Push Notification to a User (All their devices)
     */
    @Async
    /**
     * Queue a notification for a user (Persistent)
     */
    public void sendToUser(Long userId, String title, String body, Map<String, String> data) {
        queuePush(userId, title, body, data, null);
    }

    /**
     * Send Push Notification Immediately (Used by Processor)
     * Returns true if at least one message sent successfully (or no devices but
     * processed OK).
     */
    public boolean sendPushImmediately(Long userId, String title, String body, Map<String, String> data) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null)
            return false;

        boolean pushEnabled = settingsRepository.findByUserId(userId)
                .map(UserNotificationSettings::isPushNotifications)
                .orElse(true);
        if (!pushEnabled) {
            log.debug("Push notifications disabled for user {}, skipping send", userId);
            return true;
        }

        List<UserDeviceToken> tokens = tokenRepository.findByUser(user);
        if (tokens.isEmpty()) {
            // Fallback to legacy field
            if (user.getFcmToken() != null && !user.getFcmToken().isEmpty()) {
                sendToToken(user.getFcmToken(), title, body, data);
            }
            log.debug("No devices found for user {}", userId);
            return true; // No devices is not a failure of the system
        }

        List<String> validTokens = tokens.stream()
                .map(UserDeviceToken::getToken)
                .collect(Collectors.toList());

        if (validTokens.isEmpty())
            return true;

        MulticastMessage message = MulticastMessage.builder()
                .setNotification(Notification.builder()
                        .setTitle(title)
                        .setBody(body)
                        .build())
                .putAllData(data != null ? data : Map.of())
                .addAllTokens(validTokens)
                .build();

        try {
            BatchResponse response = FirebaseMessaging.getInstance().sendEachForMulticast(message);
            log.info("Sent notification to user {}: {} successes, {} failures",
                    userId, response.getSuccessCount(), response.getFailureCount());

            // Clean up invalid tokens
            if (response.getFailureCount() > 0) {
                cleanupInvalidTokens(tokens, response.getResponses());
            }
            return response.getSuccessCount() > 0 || response.getFailureCount() < validTokens.size();
        } catch (FirebaseMessagingException e) {
            log.error("Firebase error sending notification to user {}: {}", userId, e.getMessage());
            return false;
        } catch (Exception e) {
            log.error("Unexpected error sending notification to user {}", userId, e);
            return false;
        }
    }

    /**
     * Helper: Send to single token (fallback)
     */
    private void sendToToken(String token, String title, String body, Map<String, String> data) {
        Message message = Message.builder()
                .setNotification(Notification.builder()
                        .setTitle(title)
                        .setBody(body)
                        .build())
                .putAllData(data != null ? data : Map.of())
                .setToken(token)
                .build();
        try {
            FirebaseMessaging.getInstance().send(message);
        } catch (Exception e) {
            log.error("Failed to send to legacy token", e);
        }
    }

    /**
     * Send Broadcast Notification to All Active Users
     * Batches users into the NotificationQueue for background processing
     */
    @Async
    public void sendToAll(String title, String body, Map<String, String> data) {
        log.info("Starting batched broadcast notification: {}", title);

        int pageSize = 500;
        int page = 0;
        long totalQueued = 0;

        String metadataJson = null;
        if (data != null && !data.isEmpty()) {
            try {
                metadataJson = objectMapper.writeValueAsString(data);
            } catch (Exception e) {
                log.error("Failed to serialize broadcast metadata", e);
            }
        }

        while (true) {
            org.springframework.data.domain.Page<User> userPage = userRepository.findAllActiveUsers(
                    org.springframework.data.domain.PageRequest.of(page, pageSize));

            if (userPage.isEmpty()) {
                break;
            }

            List<NotificationQueue> batch = new java.util.ArrayList<>();
            LocalDateTime now = LocalDateTime.now();

            for (User user : userPage.getContent()) {
                NotificationQueue queueItem = NotificationQueue.builder()
                        .userId(user.getId())
                        .title(title)
                        .body(body)
                        .metadata(metadataJson)
                        .status(NotificationQueue.NotificationStatus.PENDING)
                        .attempts(0)
                        .nextRetryAt(now)
                        .build();
                batch.add(queueItem);
            }

            queueRepository.saveAll(batch);
            totalQueued += batch.size();
            log.debug("Queued batch of {} notifications (Page {})", batch.size(), page);

            page++;
        }

        log.info("Finished queuing broadcast. Total queued: {}", totalQueued);
    }

    private void cleanupInvalidTokens(List<UserDeviceToken> tokens, List<SendResponse> responses) {
        List<UserDeviceToken> invalidTokens = new java.util.ArrayList<>();
        int count = Math.min(tokens.size(), responses.size());
        for (int i = 0; i < count; i++) {
            SendResponse sendResponse = responses.get(i);
            if (!sendResponse.isSuccessful() && sendResponse.getException() != null) {
                MessagingErrorCode errorCode = sendResponse.getException().getMessagingErrorCode();
                if (errorCode == MessagingErrorCode.UNREGISTERED ||
                        errorCode == MessagingErrorCode.INVALID_ARGUMENT) {
                    invalidTokens.add(tokens.get(i));
                }
            }
        }
        if (!invalidTokens.isEmpty()) {
            tokenRepository.deleteAll(invalidTokens);
        }
    }

    public void sendDealerUpgradeNotification(User user) {
        log.info("Publishing Dealer Upgrade Notification event for user: {}", user.getEmail());
        String subject = "Welcome to Car World Dealer Program";
        String content = String.format("""
                <p>Congratulations <strong>%s</strong>!</p>
                <p>Your account has been upgraded to a specific <strong>Dealer Account</strong>.</p>
                <p>You can now list unlimited cars and access premium features.</p>
                <p>Please note that your dealer status is currently <strong>Pending Verification</strong>.
                Our team will review your details shortly.</p>
                """, user.getDisplayName());

        publishNotification(user, NotificationEvent.NotificationType.DEALER_UPGRADE, subject, content,
                "Go to Dashboard", null);

        // Also send Push
        sendToUser(user.getId(), "Account Upgraded", "You are now a Dealer!", null);
    }

    public void sendBatchJobCompletionNotification(User user, String jobType, String status, String details) {
        log.info("Publishing Batch Job Notification event for user: {}", user.getEmail());
        String subject = "Batch Job " + status + ": " + jobType;
        String content = String.format("""
                <p>Hello <strong>%s</strong>,</p>
                <p>Your batch job <strong>%s</strong> has <strong>%s</strong>.</p>
                <p>%s</p>
                """, user.getDisplayName(), jobType, status, details);

        publishNotification(user, NotificationEvent.NotificationType.BATCH_JOB_COMPLETION, subject, content,
                "View Dashboard",
                Map.of("jobType", jobType, "status", status));

        // Push
        sendToUser(user.getId(), "Batch Job " + status, jobType + " completed", null);
    }

    public void sendDealerVerificationNotification(User user, boolean verified) {
        if (verified) {
            log.info("Publishing Dealer Verification Approved event for user: {}", user.getEmail());
            String subject = "Dealer Verification Approved - Car World";
            String content = String.format("""
                    <p>Great news <strong>%s</strong>!</p>
                    <p>Your dealer profile has been <strong>VERIFIED</strong>.</p>
                    <p>Your listings will now carry the 'Verified Dealer' badge, increasing trust with buyers.</p>
                    """, user.getDisplayName());

            publishNotification(user, NotificationEvent.NotificationType.DEALER_VERIFICATION_APPROVED, subject, content,
                    "View Your Listings", null);

            sendToUser(user.getId(), "Dealer Verified", "Your profile is now verified!", null);
        } else {
            log.info("Publishing Dealer Verification Revoked event for user: {}", user.getEmail());
            String subject = "Important: Dealer Verification Status Update";
            String content = String.format("""
                    <p>Hello <strong>%s</strong>,</p>
                    <p>Your dealer verification status has been <strong>REVOKED</strong>.</p>
                    <p>This may be due to incomplete documentation or policy violations.</p>
                    <p>Please contact support for more information.</p>
                    """, user.getDisplayName());

            publishNotification(user, NotificationEvent.NotificationType.DEALER_VERIFICATION_REVOKED, subject, content,
                    "Contact Support", null);

            sendToUser(user.getId(), "Verification Revoked", "Your dealer status has been revoked.", null);
        }
    }

    /**
     * Publishes a notification event for async processing.
     */
    private void publishNotification(User user, NotificationEvent.NotificationType type, String subject, String content,
            String actionUrl, Map<String, Object> metadata) {
        NotificationEvent event = new NotificationEvent(this, user, type, subject, content, actionUrl, metadata);
        eventPublisher.publishEvent(event);
        log.debug("Notification event published: Type={}, User={}", type, user.getEmail());
    }

    /**
     * Queues a push notification with deduplication.
     * Use this for manual/controller triggers to ensure safety.
     *
     * @param userId         The user ID
     * @param title          Title
     * @param body           Body
     * @param data           Extra data
     * @param idempotencyKey Optional idempotency key (if null, one is generated
     *                       from content)
     */
    public void queuePush(Long userId, String title, String body, Map<String, String> data, String idempotencyKey) {
        String key = idempotencyKey;
        if (key == null || key.isBlank()) {
            // Generate content-based hash for deduplication (prevent spamming same msg)
            // Key: push:uid:{userId}:hash(title+body):time(minute)
            // This prevents same message to same user within same minute (approx)
            long timeWindow = System.currentTimeMillis() / (1000 * 60); // 1 minute buckets
            // Simple hash sufficient for basic spam prevention
            int contentHash = (title + body).hashCode();
            key = "push:" + userId + ":" + contentHash + ":" + timeWindow;
        }

        // Try to acquire lock
        boolean newRequest = idempotencyService.lock(key);
        if (!newRequest) {
            log.warn("Duplicate push notification suppressed. Key: {}", key);
            return;
        }

        // Create persistence entry
        try {
            String metadataJson = data != null ? objectMapper.writeValueAsString(data) : null;

            NotificationQueue queueItem = NotificationQueue.builder()
                    .userId(userId)
                    .title(title)
                    .body(body)
                    .metadata(metadataJson)
                    .status(NotificationQueue.NotificationStatus.PENDING)
                    .attempts(0)
                    .nextRetryAt(LocalDateTime.now()) // Ready immediately
                    .build();

            queueRepository.save(queueItem);
            log.info("Queued notification for user {}", userId);
        } catch (Exception e) {
            log.error("Failed to queue notification", e);
        }
    }

    @Transactional(readOnly = true)
    public NotificationSettingsDto getSettings(Long userId) {
        return settingsRepository.findByUserId(userId)
                .map(this::toSettingsDto)
                .orElseGet(NotificationSettingsDto::new);
    }

    @Transactional
    public NotificationSettingsDto updateSettings(Long userId, NotificationSettingsDto dto) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        UserNotificationSettings settings = settingsRepository.findByUserId(userId)
                .orElseGet(() -> UserNotificationSettings.builder().user(user).build());

        settings.setNewListings(dto.isNewListings());
        settings.setInquiries(dto.isInquiries());
        settings.setCoListingActions(dto.isCoListingActions());
        settings.setNewMessages(dto.isNewMessages());
        settings.setGroupInvites(dto.isGroupInvites());
        settings.setPriceAlerts(dto.isPriceAlerts());
        settings.setSystemNotifications(dto.isSystemNotifications());
        settings.setEmailNotifications(dto.isEmailNotifications());
        settings.setPushNotifications(dto.isPushNotifications());

        UserNotificationSettings saved = settingsRepository.save(settings);
        log.info("Updated notification settings for user {}", userId);
        return toSettingsDto(saved);
    }

    private NotificationSettingsDto toSettingsDto(UserNotificationSettings s) {
        return NotificationSettingsDto.builder()
                .newListings(s.isNewListings())
                .inquiries(s.isInquiries())
                .coListingActions(s.isCoListingActions())
                .newMessages(s.isNewMessages())
                .groupInvites(s.isGroupInvites())
                .priceAlerts(s.isPriceAlerts())
                .systemNotifications(s.isSystemNotifications())
                .emailNotifications(s.isEmailNotifications())
                .pushNotifications(s.isPushNotifications())
                .build();
    }

    @Transactional(readOnly = true)
    public Page<NotificationItemDto> getNotifications(Long userId, String filter, Pageable pageable) {
        Page<NotificationQueue> page;
        if ("unread".equalsIgnoreCase(filter)) {
            page = queueRepository.findByUserIdAndReadFalseOrderByCreatedAtDesc(userId, pageable);
        } else {
            page = queueRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        }
        return page.map(this::toItemDto);
    }

    @Transactional
    public void markAsRead(Long userId, Long notificationId) {
        queueRepository.findByIdAndUserId(notificationId, userId).ifPresent(item -> {
            if (!item.isRead()) {
                item.setRead(true);
                item.setReadAt(LocalDateTime.now());
                queueRepository.save(item);
            }
        });
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        return queueRepository.markAllAsReadByUserId(userId, LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {
        return queueRepository.countByUserIdAndReadFalse(userId);
    }

    private NotificationItemDto toItemDto(NotificationQueue q) {
        Map<String, Object> data = null;
        String type = "system";
        boolean actionable = false;
        if (q.getMetadata() != null && !q.getMetadata().isBlank()) {
            try {
                data = objectMapper.readValue(q.getMetadata(), new TypeReference<Map<String, Object>>() {});
                Object rawType = data.get("type");
                if (rawType instanceof String s && !s.isBlank()) {
                    type = s;
                }
                Object rawActionable = data.get("actionable");
                if (rawActionable instanceof Boolean b) {
                    actionable = b;
                }
            } catch (Exception e) {
                log.debug("Failed to parse metadata for notification {}: {}", q.getId(), e.getMessage());
            }
        }
        return NotificationItemDto.builder()
                .id(String.valueOf(q.getId()))
                .type(type)
                .title(q.getTitle() != null ? q.getTitle() : "")
                .message(q.getBody() != null ? q.getBody() : "")
                .timestamp(q.getCreatedAt())
                .isRead(q.isRead())
                .data(data)
                .actionable(actionable)
                .build();
    }
}
