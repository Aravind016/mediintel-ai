package com.mediintel.dto.doctor;

import jakarta.validation.constraints.NotNull;

public record DoctorAvailabilityRequest(
        @NotNull(message = "isAvailable flag is required")
        Boolean isAvailable
) {
}
