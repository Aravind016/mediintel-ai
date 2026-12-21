package com.mediintel.repository;

import com.mediintel.entity.Admission;
import com.mediintel.entity.AdmissionStatus;
import com.mediintel.entity.SeverityLevel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AdmissionRepository extends JpaRepository<Admission, Long> {

    @EntityGraph(attributePaths = {"patient", "patient.user", "admittingDoctor", "admittingDoctor.user", "ward", "bed"})
    Optional<Admission> findWithDetailsById(Long id);

    boolean existsByAdmissionCode(String admissionCode);

    boolean existsByPatientIdAndStatus(Long patientId, AdmissionStatus status);

    long countByStatus(AdmissionStatus status);

    @EntityGraph(attributePaths = {"patient", "patient.user", "admittingDoctor", "admittingDoctor.user", "ward", "bed"})
    @Query(
            value = """
                    SELECT a FROM Admission a
                    WHERE (:patientId IS NULL OR a.patient.id = :patientId)
                      AND (:wardId IS NULL OR a.ward.id = :wardId)
                      AND (:status IS NULL OR a.status = :status)
                      AND (:severity IS NULL OR a.severity = :severity)
                    """,
            countQuery = """
                    SELECT COUNT(a) FROM Admission a
                    WHERE (:patientId IS NULL OR a.patient.id = :patientId)
                      AND (:wardId IS NULL OR a.ward.id = :wardId)
                      AND (:status IS NULL OR a.status = :status)
                      AND (:severity IS NULL OR a.severity = :severity)
                    """
    )
    Page<Admission> searchAdmissions(
            @Param("patientId") Long patientId,
            @Param("wardId") Long wardId,
            @Param("status") AdmissionStatus status,
            @Param("severity") SeverityLevel severity,
            Pageable pageable
    );
}
