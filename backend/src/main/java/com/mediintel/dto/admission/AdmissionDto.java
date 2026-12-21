package com.mediintel.dto.admission;

import com.mediintel.entity.Admission;
import com.mediintel.entity.AdmissionStatus;
import com.mediintel.entity.SeverityLevel;

import java.time.LocalDateTime;

public record AdmissionDto(
        Long id,
        String admissionCode,
        Long patientId,
        String patientCode,
        String patientName,
        Long admittingDoctorId,
        String admittingDoctorName,
        Long wardId,
        String wardName,
        Long bedId,
        String bedNumber,
        SeverityLevel severity,
        AdmissionStatus status,
        LocalDateTime admissionDate,
        LocalDateTime dischargeDate,
        String reason,
        String dischargeSummary
) {
    public static AdmissionDto from(Admission a) {
        return new AdmissionDto(
                a.getId(),
                a.getAdmissionCode(),
                a.getPatient().getId(),
                a.getPatient().getPatientCode(),
                a.getPatient().getUser().getFullName(),
                a.getAdmittingDoctor().getId(),
                a.getAdmittingDoctor().getUser().getFullName(),
                a.getWard().getId(),
                a.getWard().getName(),
                a.getBed() != null ? a.getBed().getId() : null,
                a.getBed() != null ? a.getBed().getBedNumber() : null,
                a.getSeverity(),
                a.getStatus(),
                a.getAdmissionDate(),
                a.getDischargeDate(),
                a.getReason(),
                a.getDischargeSummary()
        );
    }
}
