package com.mediintel.dto.diagnostics;

import com.mediintel.entity.DiagnosticStatus;
import com.mediintel.entity.DiagnosticTest;
import com.mediintel.entity.TestPriority;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DiagnosticTestDto(
        Long id,
        String testCode,
        Long patientId,
        String patientCode,
        String patientName,
        Long orderedByDoctorId,
        String orderedByDoctorName,
        Long assignedStaffId,
        String assignedStaffName,
        String testName,
        String testCategory,
        TestPriority priority,
        DiagnosticStatus status,
        LocalDateTime orderedAt,
        LocalDateTime completedAt,
        String notes,
        BigDecimal cost
) {
    public static DiagnosticTestDto from(DiagnosticTest dt) {
        return new DiagnosticTestDto(
                dt.getId(),
                dt.getTestCode(),
                dt.getPatient().getId(),
                dt.getPatient().getPatientCode(),
                dt.getPatient().getUser().getFullName(),
                dt.getOrderedByDoctor().getId(),
                dt.getOrderedByDoctor().getUser().getFullName(),
                dt.getAssignedStaff() != null ? dt.getAssignedStaff().getId() : null,
                dt.getAssignedStaff() != null ? dt.getAssignedStaff().getUser().getFullName() : null,
                dt.getTestName(),
                dt.getTestCategory(),
                dt.getPriority(),
                dt.getStatus(),
                dt.getOrderedAt(),
                dt.getCompletedAt(),
                dt.getNotes(),
                dt.getCost()
        );
    }
}
