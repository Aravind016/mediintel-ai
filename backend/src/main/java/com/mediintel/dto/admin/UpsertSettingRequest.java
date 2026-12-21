package com.mediintel.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpsertSettingRequest(
        @NotBlank(message = "Setting key is required")
        @Size(max = 80)
        String settingKey,

        @NotBlank(message = "Setting value is required")
        @Size(max = 255)
        String settingValue,

        @Size(max = 300)
        String description
) {
}
