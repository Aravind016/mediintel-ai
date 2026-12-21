package com.mediintel.dto.admission;

import com.mediintel.entity.SeverityLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdmitPatientRequest(
        @NotNull(message = "Patient ID is required")
        Long patientId,

        @NotNull(message = "Admitting doctor ID is required")
        Long admittingDoctorId,

        @NotNull(message = "Ward ID is required")
        Long wardId,

        Long bedId,

        @NotNull(message = "Severity level is required")
        SeverityLevel severity,

        @NotBlank(message = "Reason for admission is required")
        @Size(max = 500)
        String reason
) {
}
