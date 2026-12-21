package com.mediintel.dto.medical;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreatePrescriptionRequest(
        @NotBlank(message = "Medication name is required")
        @Size(max = 150)
        String medicationName,

        @NotBlank(message = "Dosage is required")
        @Size(max = 80)
        String dosage,

        @NotBlank(message = "Frequency is required")
        @Size(max = 80)
        String frequency,

        @NotNull(message = "Duration days is required")
        @Min(1)
        Integer durationDays,

        @Size(max = 300)
        String instructions
) {
}
