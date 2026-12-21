package com.mediintel.dto.appointment;

import jakarta.validation.constraints.Size;

public record CancelAppointmentRequest(
        @Size(max = 300)
        String cancellationReason
) {
}
