package ru.nsuem.monitor.dto;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        String username,
        String role
) {
}
