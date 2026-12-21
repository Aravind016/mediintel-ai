package com.mediintel.dto.patient;

import com.mediintel.entity.Gender;
import com.mediintel.entity.Patient;
import com.mediintel.entity.User;
import com.mediintel.entity.UserStatus;

import java.time.Instant;
import java.time.LocalDate;

public record PatientDto(
        Long id,
        Long userId,
        String patientCode,
        String fullName,
        String email,
        String phone,
        UserStatus accountStatus,
        LocalDate dateOfBirth,
        Integer age,
        Gender gender,
        String bloodGroup,
        String address,
        String emergencyContactName,
        String emergencyContactPhone,
        String allergies,
        String chronicConditions,
        String medicalHistorySummary,
        Instant createdAt,
        Instant updatedAt
) {
    public static PatientDto from(Patient patient) {
        User u = patient.getUser();
        return new PatientDto(
                patient.getId(),
                u.getId(),
                patient.getPatientCode(),
                u.getFullName(),
                u.getEmail(),
                u.getPhone(),
                u.getStatus(),
                patient.getDateOfBirth(),
                patient.getAge(),
                patient.getGender(),
                patient.getBloodGroup(),
                patient.getAddress(),
                patient.getEmergencyContactName(),
                patient.getEmergencyContactPhone(),
                patient.getAllergies(),
                patient.getChronicConditions(),
                patient.getMedicalHistorySummary(),
                patient.getCreatedAt(),
                patient.getUpdatedAt()
        );
    }
}
