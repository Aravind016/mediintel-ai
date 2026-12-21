package com.mediintel.dto.doctor;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record UpdateMyDoctorProfileRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120)
        String fullName,

        @Size(max = 25)
        String phone,

        @NotBlank(message = "Specialization is required")
        @Size(max = 120)
        String specialization,

        @NotBlank(message = "Qualifications are required")
        @Size(max = 255)
        String qualifications,

        @Min(0)
        @Max(70)
        Integer experienceYears,

        @DecimalMin(value = "0.0")
        BigDecimal consultationFee,

        Boolean isAvailable
) {
}
