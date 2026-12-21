package com.mediintel.repository;

import com.mediintel.entity.LabReport;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LabReportRepository extends JpaRepository<LabReport, Long> {

    @EntityGraph(attributePaths = {"diagnosticTest", "diagnosticTest.patient", "diagnosticTest.patient.user", "uploadedByStaff", "uploadedByStaff.user"})
    Optional<LabReport> findByDiagnosticTestId(Long diagnosticTestId);

    boolean existsByDiagnosticTestId(Long diagnosticTestId);
}
