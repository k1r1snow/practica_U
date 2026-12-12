package ru.nsuem.monitor.dto;

import java.time.Instant;

public record AppResponse(
        Long id,
        String name,
        String healthUrl,
        String description,
        int timeoutMs,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {
}
