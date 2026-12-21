package com.mediintel.dto.resource;

import java.time.LocalDate;

public record DoctorRecommendationDto(
        Long doctorId,
        String doctorCode,
        String doctorName,
        String departmentName,
        LocalDate date,
        long bookedCountOnDate,
        int maxDailyAppointments,
        int openSlotsCount,
        String nextAvailableStartTime,
        double utilizationPercent,
        String recommendationReason
) {
}
