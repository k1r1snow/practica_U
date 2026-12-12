package ru.nsuem.monitor.dto;

import ru.nsuem.monitor.model.FailureCategory;

import java.time.Instant;

public record DowntimeIntervalDto(
        Long id,
        Long appId,
        String appName,
        Instant from,
        Instant to,
        boolean ongoing,
        long durationSeconds,
        FailureCategory failureCategory,
        String errorMessage,
        int failedChecksCount
) {
}
