package com.mediintel.dto.medical;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateMedicalRecordRequest(
        @Size(max = 4000)
        String symptoms,

        @Size(max = 500)
        String diagnosis,

        @Size(max = 4000)
        String treatmentPlan,

        @Size(max = 4000)
        String clinicalNotes,

        @Size(max = 500)
        String vitalsSummary,

        LocalDate followUpDate
) {
}
