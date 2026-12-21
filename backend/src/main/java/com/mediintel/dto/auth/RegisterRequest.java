package com.mediintel.dto.auth;

import com.mediintel.entity.Gender;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Size(max = 150)
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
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
        String emergencyContactPhone
) {
}
