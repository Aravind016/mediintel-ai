package com.mediintel.repository;

import com.mediintel.entity.MedicalRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Long> {

    @EntityGraph(attributePaths = {"patient", "patient.user", "doctor", "doctor.user"})
    Optional<MedicalRecord> findWithDetailsById(Long id);

    boolean existsByRecordCode(String recordCode);

    @EntityGraph(attributePaths = {"patient", "patient.user", "doctor", "doctor.user"})
    @Query(
            value = """
                    SELECT m FROM MedicalRecord m
                    WHERE (:patientId IS NULL OR m.patient.id = :patientId)
                      AND (:doctorId IS NULL OR m.doctor.id = :doctorId)
                    """,
            countQuery = """
                    SELECT COUNT(m) FROM MedicalRecord m
                    WHERE (:patientId IS NULL OR m.patient.id = :patientId)
                      AND (:doctorId IS NULL OR m.doctor.id = :doctorId)
                    """
    )
    Page<MedicalRecord> searchRecords(
            @Param("patientId") Long patientId,
            @Param("doctorId") Long doctorId,
            Pageable pageable
    );
}
