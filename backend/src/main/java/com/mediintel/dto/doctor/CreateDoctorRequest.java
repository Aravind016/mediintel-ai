package com.mediintel.dto.doctor;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateDoctorRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120)
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Size(max = 150)
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100)
        String password,

        @Size(max = 25)
        String phone,

        @NotNull(message = "Department ID is required")
        Long departmentId,

        @NotBlank(message = "License number is required")
        @Size(max = 60)
        String licenseNumber,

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

        Boolean isAvailable,

        @Min(1)
        @Max(100)
        Integer maxDailyAppointments
) {
}
