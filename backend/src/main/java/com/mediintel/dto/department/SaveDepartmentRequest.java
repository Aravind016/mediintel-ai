package com.mediintel.dto.department;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveDepartmentRequest(
        @NotBlank(message = "Department name is required")
        @Size(min = 2, max = 100)
        String name,

        @NotBlank(message = "Department code is required")
        @Size(min = 2, max = 20)
        String code,

        @Size(max = 500)
        String description,

        Boolean isActive
) {
}
