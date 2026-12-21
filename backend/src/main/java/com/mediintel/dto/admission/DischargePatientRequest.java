package com.mediintel.dto.admission;

import jakarta.validation.constraints.Size;

public record DischargePatientRequest(
        @Size(max = 4000)
        String dischargeSummary
) {
}
