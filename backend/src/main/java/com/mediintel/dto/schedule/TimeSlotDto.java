package com.mediintel.dto.schedule;

import java.time.LocalTime;

public record TimeSlotDto(
        LocalTime startTime,
        LocalTime endTime,
        boolean available
) {
}
