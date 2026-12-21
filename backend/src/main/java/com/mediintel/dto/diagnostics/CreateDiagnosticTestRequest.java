package com.mediintel.dto.diagnostics;

import com.mediintel.entity.TestPriority;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateDiagnosticTestRequest(
        @NotNull(message = "Patient ID is required")
        Long patientId,

        Long orderedByDoctorId,

        @NotBlank(message = "Test name is required")
        @Size(max = 150)
        String testName,

        @NotBlank(message = "Test category is required")
        @Size(max = 80)
        String testCategory,

        TestPriority priority,

        @Size(max = 500)
        String notes,

        @DecimalMin("0.0")
        BigDecimal cost
) {
}
