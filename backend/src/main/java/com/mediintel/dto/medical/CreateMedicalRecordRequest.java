package com.mediintel.dto.medical;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateMedicalRecordRequest(
        @NotNull(message = "Patient ID is required")
        Long patientId,

        Long appointmentId,
        Long admissionId,

        @Size(max = 4000)
        String symptoms,

        @NotBlank(message = "Diagnosis is required")
        @Size(max = 500)
        String diagnosis,

        @Size(max = 4000)
        String treatmentPlan,

        @Size(max = 4000)
        String clinicalNotes,

        @Size(max = 500)
        String vitalsSummary,

        LocalDate followUpDate,

        @Valid
        List<CreatePrescriptionRequest> prescriptions
) {
}
