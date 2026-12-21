package com.mediintel.dto.patient;

import com.mediintel.entity.Gender;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record CreatePatientRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120)
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Size(max = 150)
        String email,

        @Size(min = 8, max = 100, message = "Password must be at least 8 characters when provided")
        String password,

        @Size(max = 25)
        String phone,

        @NotNull(message = "Gender is required")
        Gender gender,

        LocalDate dateOfBirth,

        @Min(value = 0, message = "Age cannot be negative")
        @Max(value = 130, message = "Age cannot exceed 130")
        Integer age,

        @Pattern(regexp = "^(A\\+|A-|B\\+|B-|AB\\+|AB-|O\\+|O-)?$", message = "Invalid blood group")
        String bloodGroup,

        @Size(max = 300)
        String address,

        @Size(max = 120)
        String emergencyContactName,

        @Size(max = 25)
        String emergencyContactPhone,

        @Size(max = 500)
        String allergies,

        @Size(max = 500)
        String chronicConditions,

        @Size(max = 4000)
        String medicalHistorySummary
) {
}
