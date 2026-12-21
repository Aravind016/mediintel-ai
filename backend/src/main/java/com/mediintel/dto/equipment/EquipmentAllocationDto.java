package com.mediintel.dto.equipment;

import com.mediintel.entity.EquipmentAllocation;
import com.mediintel.entity.EquipmentAllocationStatus;

import java.time.LocalDateTime;

public record EquipmentAllocationDto(
        Long id,
        Long equipmentId,
        String assetCode,
        String equipmentName,
        Long patientId,
        String patientName,
        Long departmentId,
        String departmentName,
        EquipmentAllocationStatus status,
        LocalDateTime allocatedAt,
        LocalDateTime expectedReturnAt,
        LocalDateTime returnedAt,
        String purpose
) {
    public static EquipmentAllocationDto from(EquipmentAllocation ea) {
        return new EquipmentAllocationDto(
                ea.getId(),
                ea.getEquipment().getId(),
                ea.getEquipment().getAssetCode(),
                ea.getEquipment().getName(),
                ea.getPatient() != null ? ea.getPatient().getId() : null,
                ea.getPatient() != null ? ea.getPatient().getUser().getFullName() : null,
                ea.getDepartment() != null ? ea.getDepartment().getId() : null,
                ea.getDepartment() != null ? ea.getDepartment().getName() : null,
                ea.getStatus(),
                ea.getAllocatedAt(),
                ea.getExpectedReturnAt(),
                ea.getReturnedAt(),
                ea.getPurpose()
        );
    }
}
