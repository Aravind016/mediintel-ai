package com.mediintel.dto.equipment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateEquipmentRequest(
        @NotBlank(message = "Asset code is required")
        @Size(max = 40)
        String assetCode,

        @NotBlank(message = "Equipment name is required")
        @Size(max = 150)
        String name,

        @NotBlank(message = "Category is required")
        @Size(max = 80)
        String category,

        Long departmentId,

        @Size(max = 100)
        String serialNumber,

        LocalDate purchaseDate,
        LocalDate lastMaintenanceDate,
        LocalDate nextMaintenanceDate,

        @Size(max = 500)
        String notes
) {
}
