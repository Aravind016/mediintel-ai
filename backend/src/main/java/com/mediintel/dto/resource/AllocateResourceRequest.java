package com.mediintel.dto.resource;

import com.mediintel.entity.SeverityLevel;
import jakarta.validation.constraints.NotBlank;

public record AllocateResourceRequest(
        @NotBlank String resourceType, // "BED" or "EQUIPMENT"
        Long admissionId,
        Long equipmentId,
        Long preferredWardId,
        Long bedId,
        SeverityLevel severity,
        Long patientId,
        Long departmentId,
        String purpose,
        String notes
) {
}
