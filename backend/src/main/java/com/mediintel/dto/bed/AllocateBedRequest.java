package com.mediintel.dto.bed;

import com.mediintel.entity.SeverityLevel;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AllocateBedRequest(
        @NotNull(message = "Admission ID is required")
        Long admissionId,

        Long bedId,

        Long preferredWardId,

        SeverityLevel priorityLevel,

        @Size(max = 300)
        String notes
) {
}
