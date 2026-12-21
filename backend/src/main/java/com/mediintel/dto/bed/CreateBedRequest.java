package com.mediintel.dto.bed;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateBedRequest(
        @NotNull(message = "Ward ID is required")
        Long wardId,

        @NotBlank(message = "Bed number is required")
        @Size(max = 30)
        String bedNumber,

        @Size(max = 255)
        String notes
) {
}
