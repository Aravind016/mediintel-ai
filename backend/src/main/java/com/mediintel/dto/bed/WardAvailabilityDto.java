package com.mediintel.dto.bed;

import com.mediintel.entity.WardType;

import java.math.BigDecimal;

public record WardAvailabilityDto(
        Long wardId,
        String wardName,
        WardType wardType,
        Integer floorNumber,
        Integer totalCapacity,
        BigDecimal dailyRate,
        long totalBeds,
        long availableBeds,
        long occupiedBeds,
        long maintenanceBeds,
        double occupancyPercent,
        boolean shortageAlert
) {
}
