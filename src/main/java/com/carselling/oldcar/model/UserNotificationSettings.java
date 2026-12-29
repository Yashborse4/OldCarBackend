package com.carselling.oldcar.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_notification_settings", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_notification_settings_user", columnNames = "user_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserNotificationSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Builder.Default
    @Column(name = "new_listings", nullable = false)
    private boolean newListings = true;

    @Builder.Default
    @Column(name = "inquiries", nullable = false)
    private boolean inquiries = true;

    @Builder.Default
    @Column(name = "co_listing_actions", nullable = false)
    private boolean coListingActions = true;

    @Builder.Default
    @Column(name = "new_messages", nullable = false)
    private boolean newMessages = true;

    @Builder.Default
    @Column(name = "group_invites", nullable = false)
    private boolean groupInvites = true;

    @Builder.Default
    @Column(name = "price_alerts", nullable = false)
    private boolean priceAlerts = true;

    @Builder.Default
    @Column(name = "system_notifications", nullable = false)
    private boolean systemNotifications = true;

    @Builder.Default
    @Column(name = "email_notifications", nullable = false)
    private boolean emailNotifications = true;

    @Builder.Default
    @Column(name = "push_notifications", nullable = false)
    private boolean pushNotifications = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
