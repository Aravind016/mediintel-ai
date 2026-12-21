package com.mediintel.dto.equipment;

import com.mediintel.entity.Equipment;
import com.mediintel.entity.EquipmentStatus;

import java.time.LocalDate;

public record EquipmentDto(
        Long id,
        String assetCode,
        String name,
        String category,
        Long departmentId,
        String departmentName,
        String serialNumber,
        EquipmentStatus status,
        LocalDate purchaseDate,
        LocalDate lastMaintenanceDate,
        LocalDate nextMaintenanceDate,
        String notes
) {
    public static EquipmentDto from(Equipment e) {
        return new EquipmentDto(
                e.getId(),
                e.getAssetCode(),
                e.getName(),
                e.getCategory(),
                e.getDepartment() != null ? e.getDepartment().getId() : null,
                e.getDepartment() != null ? e.getDepartment().getName() : null,
                e.getSerialNumber(),
                e.getStatus(),
                e.getPurchaseDate(),
                e.getLastMaintenanceDate(),
                e.getNextMaintenanceDate(),
                e.getNotes()
        );
    }
}
