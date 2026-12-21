package com.mediintel.repository;

import com.mediintel.entity.DiagnosticStatus;
import com.mediintel.entity.DiagnosticTest;
import com.mediintel.entity.TestPriority;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DiagnosticTestRepository extends JpaRepository<DiagnosticTest, Long> {

    @EntityGraph(attributePaths = {"patient", "patient.user", "orderedByDoctor", "orderedByDoctor.user", "assignedStaff", "assignedStaff.user"})
    Optional<DiagnosticTest> findWithDetailsById(Long id);

    boolean existsByTestCode(String testCode);

    @EntityGraph(attributePaths = {"patient", "patient.user", "orderedByDoctor", "orderedByDoctor.user", "assignedStaff", "assignedStaff.user"})
    @Query(
            value = """
                    SELECT dt FROM DiagnosticTest dt
                    WHERE (:patientId IS NULL OR dt.patient.id = :patientId)
                      AND (:doctorId IS NULL OR dt.orderedByDoctor.id = :doctorId)
                      AND (:status IS NULL OR dt.status = :status)
                      AND (:priority IS NULL OR dt.priority = :priority)
                    """,
            countQuery = """
                    SELECT COUNT(dt) FROM DiagnosticTest dt
                    WHERE (:patientId IS NULL OR dt.patient.id = :patientId)
                      AND (:doctorId IS NULL OR dt.orderedByDoctor.id = :doctorId)
                      AND (:status IS NULL OR dt.status = :status)
                      AND (:priority IS NULL OR dt.priority = :priority)
                    """
    )
    Page<DiagnosticTest> searchTests(
            @Param("patientId") Long patientId,
            @Param("doctorId") Long doctorId,
            @Param("status") DiagnosticStatus status,
            @Param("priority") TestPriority priority,
            Pageable pageable
    );
}
