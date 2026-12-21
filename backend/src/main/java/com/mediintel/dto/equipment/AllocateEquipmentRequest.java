package com.mediintel.dto.equipment;

import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record AllocateEquipmentRequest(
        Long patientId,
        Long departmentId,
        LocalDateTime expectedReturnAt,

        @Size(max = 300)
        String purpose
) {
}
