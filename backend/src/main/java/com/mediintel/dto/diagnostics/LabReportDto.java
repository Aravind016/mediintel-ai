package com.mediintel.dto.diagnostics;

import com.mediintel.entity.LabReport;

import java.time.LocalDateTime;

public record LabReportDto(
        Long id,
        Long diagnosticTestId,
        String testCode,
        String testName,
        Long patientId,
        String patientName,
        Long uploadedByStaffId,
        String uploadedByStaffName,
        String reportTitle,
        String resultSummary,
        String findings,
        String referenceRange,
        Boolean isAbnormal,
        String filePath,
        LocalDateTime reportedAt
) {
    public static LabReportDto from(LabReport lr) {
        return new LabReportDto(
                lr.getId(),
                lr.getDiagnosticTest().getId(),
                lr.getDiagnosticTest().getTestCode(),
                lr.getDiagnosticTest().getTestName(),
                lr.getDiagnosticTest().getPatient().getId(),
                lr.getDiagnosticTest().getPatient().getUser().getFullName(),
                lr.getUploadedByStaff() != null ? lr.getUploadedByStaff().getId() : null,
                lr.getUploadedByStaff() != null ? lr.getUploadedByStaff().getUser().getFullName() : null,
                lr.getReportTitle(),
                lr.getResultSummary(),
                lr.getFindings(),
                lr.getReferenceRange(),
                lr.getIsAbnormal(),
                lr.getFilePath(),
                lr.getReportedAt()
        );
    }
}
