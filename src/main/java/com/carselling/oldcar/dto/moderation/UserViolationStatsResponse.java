package com.carselling.oldcar.dto.moderation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserViolationStatsResponse {
    private Long userId;
    private String username;
    private long totalReports;
    private long pendingReports;
    private long approvedReports;
    private long rejectedReports;
    private LocalDateTime lastReportDate;
}
