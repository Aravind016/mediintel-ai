package com.mediintel.dto.doctor;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record UpdateDoctorRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120)
        String fullName,

        @Size(max = 25)
        String phone,

        @NotNull(message = "Department ID is required")
        Long departmentId,

        @NotBlank(message = "Specialization is required")
        @Size(max = 120)
        String specialization,

        @NotBlank(message = "Qualifications are required")
        @Size(max = 255)
        String qualifications,

        @Min(0)
        @Max(70)
        Integer experienceYears,

        @NotNull(message = "Consultation fee is required")
        @DecimalMin(value = "0.0")
        BigDecimal consultationFee,

        @NotNull(message = "Availability flag is required")
        Boolean isAvailable,

        @NotNull(message = "Max daily appointments is required")
        @Min(1)
        @Max(100)
        Integer maxDailyAppointments
) {
}
