package com.mediintel.dto.equipment;

import com.mediintel.entity.EquipmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateEquipmentStatusRequest(
        @NotNull(message = "Status is required")
        EquipmentStatus status,

        LocalDate lastMaintenanceDate,
        LocalDate nextMaintenanceDate,

        @Size(max = 500)
        String notes
) {
}
