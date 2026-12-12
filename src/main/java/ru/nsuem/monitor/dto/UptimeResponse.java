package ru.nsuem.monitor.dto;

import java.time.Instant;
import java.util.List;

public record UptimeResponse(
        Instant periodFrom,
        Instant periodTo,
        long periodDurationSeconds,
        double overallUptimePercentage,
        List<AppUptimeDto> applications
) {
}
