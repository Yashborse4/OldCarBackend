package com.carselling.oldcar.dto.notification;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationItemDto {
    private String id;
    private String type;
    private String title;
    private String message;
    private LocalDateTime timestamp;
    private boolean isRead;
    private Map<String, Object> data;
    private boolean actionable;
}
