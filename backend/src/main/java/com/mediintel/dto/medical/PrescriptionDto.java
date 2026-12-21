package com.mediintel.dto.medical;

import com.mediintel.entity.Prescription;

import java.time.LocalDateTime;

public record PrescriptionDto(
        Long id,
        Long medicalRecordId,
        String medicationName,
        String dosage,
        String frequency,
        Integer durationDays,
        String instructions,
        LocalDateTime prescribedAt
) {
    public static PrescriptionDto from(Prescription p) {
        return new PrescriptionDto(
                p.getId(),
                p.getMedicalRecord().getId(),
                p.getMedicationName(),
                p.getDosage(),
                p.getFrequency(),
                p.getDurationDays(),
                p.getInstructions(),
                p.getPrescribedAt()
        );
    }
}
