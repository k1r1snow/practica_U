package ru.nsuem.monitor.dto;

import java.time.Instant;
import java.util.List;

public record DowntimesResponse(
        Instant periodFrom,
        Instant periodTo,
        Long appId,
        int totalIntervals,
        long totalDowntimeSeconds,
        List<FailureBreakdownDto> failureBreakdown,
        List<DowntimeIntervalDto> downtimes
) {
}
