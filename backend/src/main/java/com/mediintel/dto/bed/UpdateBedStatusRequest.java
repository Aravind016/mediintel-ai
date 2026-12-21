package com.mediintel.dto.bed;

import com.mediintel.entity.BedStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateBedStatusRequest(
        @NotNull(message = "Bed status is required")
        BedStatus status,

        @Size(max = 255)
        String notes
) {
}
