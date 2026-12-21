package com.mediintel.dto.schedule;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateDoctorLeaveRequest(
        @NotNull(message = "Doctor ID is required")
        Long doctorId,

        @NotNull(message = "Leave date is required")
        LocalDate leaveDate,

        @Size(max = 255)
        String reason
) {
}
