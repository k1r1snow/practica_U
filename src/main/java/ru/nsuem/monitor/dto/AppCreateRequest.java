package ru.nsuem.monitor.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AppCreateRequest(
        @NotBlank(message = "Application name must not be blank")
        @Size(max = 128, message = "Application name must not exceed 128 characters")
        String name,

        @NotBlank(message = "Health URL must not be blank")
        @Pattern(regexp = "^https?://.+", message = "Health URL must start with http:// or https://")
        @Size(max = 512, message = "Health URL must not exceed 512 characters")
        String healthUrl,

        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description,

        @Min(value = 500, message = "Timeout must be at least 500 ms")
        @Max(value = 60000, message = "Timeout must not exceed 60000 ms")
        Integer timeoutMs,

        Boolean enabled
) {
}
