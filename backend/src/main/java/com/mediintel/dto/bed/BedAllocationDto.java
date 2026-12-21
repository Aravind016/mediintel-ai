package com.mediintel.dto.bed;

import com.mediintel.entity.AllocationStatus;
import com.mediintel.entity.BedAllocation;
import com.mediintel.entity.SeverityLevel;

import java.time.LocalDateTime;

public record BedAllocationDto(
        Long id,
        Long bedId,
        String bedNumber,
        Long wardId,
        String wardName,
        Long patientId,
        String patientCode,
        String patientName,
        Long admissionId,
        String admissionCode,
        SeverityLevel priorityLevel,
        AllocationStatus status,
        LocalDateTime allocatedAt,
        LocalDateTime releasedAt,
        String notes
) {
    public static BedAllocationDto from(BedAllocation ba) {
        return new BedAllocationDto(
                ba.getId(),
                ba.getBed().getId(),
                ba.getBed().getBedNumber(),
                ba.getBed().getWard().getId(),
                ba.getBed().getWard().getName(),
                ba.getPatient().getId(),
                ba.getPatient().getPatientCode(),
                ba.getPatient().getUser().getFullName(),
                ba.getAdmission().getId(),
                ba.getAdmission().getAdmissionCode(),
                ba.getPriorityLevel(),
                ba.getStatus(),
                ba.getAllocatedAt(),
                ba.getReleasedAt(),
                ba.getNotes()
        );
    }
}
