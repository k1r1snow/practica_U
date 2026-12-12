package ru.nsuem.monitor.dto;

import ru.nsuem.monitor.model.FailureCategory;

public record FailureBreakdownDto(
        FailureCategory category,
        long failedChecksCount,
        long downtimePeriodsCount,
        long downtimeSeconds
) {
}
