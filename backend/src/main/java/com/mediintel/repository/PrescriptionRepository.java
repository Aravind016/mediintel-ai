package com.mediintel.repository;

import com.mediintel.entity.Prescription;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    @EntityGraph(attributePaths = {"doctor", "doctor.user"})
    List<Prescription> findByMedicalRecordIdOrderByIdAsc(Long medicalRecordId);

    @EntityGraph(attributePaths = {"doctor", "doctor.user", "medicalRecord"})
    List<Prescription> findByPatientIdOrderByPrescribedAtDesc(Long patientId);
}
