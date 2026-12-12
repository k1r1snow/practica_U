package ru.nsuem.monitor.dto;

import java.util.List;

public record AppUptimeDto(
        Long appId,
        String appName,
        String healthUrl,
        double uptimePercentage,
        long totalDurationSeconds,
        long uptimeSeconds,
        long downtimeSeconds,
        long totalChecks,
        long successfulChecks,
        long failedChecks,
        int downtimePeriodsCount,
        List<FailureBreakdownDto> failureBreakdown
) {
}
