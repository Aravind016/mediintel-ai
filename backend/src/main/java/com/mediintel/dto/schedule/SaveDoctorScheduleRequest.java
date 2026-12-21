package com.mediintel.dto.schedule;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record SaveDoctorScheduleRequest(
        @NotNull(message = "Doctor ID is required")
        Long doctorId,

        @NotNull(message = "Day of week is required")
        DayOfWeek dayOfWeek,

        @NotNull(message = "Start time is required")
        LocalTime startTime,

        @NotNull(message = "End time is required")
        LocalTime endTime,

        @Min(value = 10, message = "Slot duration must be at least 10 minutes")
        @Max(value = 120, message = "Slot duration cannot exceed 120 minutes")
        Integer slotDurationMinutes,

        Boolean isActive
) {
}
