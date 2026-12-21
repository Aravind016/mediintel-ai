package com.mediintel.dto.medical;

import com.mediintel.entity.MedicalRecord;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record MedicalRecordDto(
        Long id,
        String recordCode,
        Long patientId,
        String patientCode,
        String patientName,
        Long doctorId,
        String doctorCode,
        String doctorName,
        Long appointmentId,
        Long admissionId,
        LocalDateTime visitDate,
        String symptoms,
        String diagnosis,
        String treatmentPlan,
        String clinicalNotes,
        String vitalsSummary,
        LocalDate followUpDate,
        List<PrescriptionDto> prescriptions
) {
    public static MedicalRecordDto from(MedicalRecord m, List<PrescriptionDto> prescriptions) {
        return new MedicalRecordDto(
                m.getId(),
                m.getRecordCode(),
                m.getPatient().getId(),
                m.getPatient().getPatientCode(),
                m.getPatient().getUser().getFullName(),
                m.getDoctor().getId(),
                m.getDoctor().getDoctorCode(),
                m.getDoctor().getUser().getFullName(),
                m.getAppointment() != null ? m.getAppointment().getId() : null,
                m.getAdmission() != null ? m.getAdmission().getId() : null,
                m.getVisitDate(),
                m.getSymptoms(),
                m.getDiagnosis(),
                m.getTreatmentPlan(),
                m.getClinicalNotes(),
                m.getVitalsSummary(),
                m.getFollowUpDate(),
                prescriptions
        );
    }
}
