package com.mediintel.dto.diagnostics;

import jakarta.validation.constraints.NotNull;

public record AssignTestRequest(
        @NotNull(message = "Staff ID is required")
        Long staffId
) {
}
