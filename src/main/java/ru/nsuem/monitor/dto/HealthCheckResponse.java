package ru.nsuem.monitor.dto;

import ru.nsuem.monitor.model.FailureCategory;
import ru.nsuem.monitor.model.HealthStatus;

import java.time.Instant;

public record HealthCheckResponse(
        Long id,
        Long appId,
        String appName,
        Instant checkedAt,
        HealthStatus status,
        boolean available,
        Integer httpStatus,
        long responseTimeMs,
        FailureCategory failureCategory,
        String errorMessage,
        String rawDetails
) {
}
