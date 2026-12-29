package com.carselling.oldcar.dto.notification;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationSettingsDto {
    @Builder.Default
    private boolean newListings = true;
    @Builder.Default
    private boolean inquiries = true;
    @Builder.Default
    private boolean coListingActions = true;
    @Builder.Default
    private boolean newMessages = true;
    @Builder.Default
    private boolean groupInvites = true;
    @Builder.Default
    private boolean priceAlerts = true;
    @Builder.Default
    private boolean systemNotifications = true;
    @Builder.Default
    private boolean emailNotifications = true;
    @Builder.Default
    private boolean pushNotifications = true;
}
