package com.mediintel.dto.schedule;

import java.time.LocalDate;
import java.util.List;

public record DoctorSlotsResponse(
        Long doctorId,
        String doctorName,
        LocalDate date,
        boolean doctorAvailable,
        boolean onLeave,
        List<TimeSlotDto> slots
) {
}
