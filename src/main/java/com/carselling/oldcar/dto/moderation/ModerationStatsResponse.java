package com.carselling.oldcar.dto.moderation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModerationStatsResponse {
    private long totalReports;
    private long pendingReports;
    private long underReviewReports;
    private long approvedReports;
    private long rejectedReports;
    private long resolvedReports;
    private double averageResolutionTime; // in hours
    private List<UserViolationStatsResponse> topReportedUsers;
}
