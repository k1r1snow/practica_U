package ru.nsuem.monitor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Username must not be blank")
        @Size(min = 3, max = 64, message = "Username length must be between 3 and 64 characters")
        String username,
        @NotBlank(message = "Password must not be blank")
        @Size(min = 6, max = 128, message = "Password length must be between 6 and 128 characters")
        String password
) {
}
