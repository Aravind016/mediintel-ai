package com.mediintel.dto.resource;

import com.mediintel.entity.SeverityLevel;
import com.mediintel.entity.WardType;

public record BedRecommendationDto(
        Long wardId,
        String wardName,
        WardType wardType,
        Long availableBeds,
        SeverityLevel severity,
        String optimizationReason
) {
}
