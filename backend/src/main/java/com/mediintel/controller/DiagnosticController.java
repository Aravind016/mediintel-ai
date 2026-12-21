package com.mediintel.controller;

import com.mediintel.dto.ApiResponse;
import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.diagnostics.*;
import com.mediintel.entity.DiagnosticStatus;
import com.mediintel.entity.StaffType;
import com.mediintel.entity.TestPriority;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.service.DiagnosticService;
import com.mediintel.util.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/diagnostics")
public class DiagnosticController {

    private final DiagnosticService diagnosticService;

    public DiagnosticController(DiagnosticService diagnosticService) {
        this.diagnosticService = diagnosticService;
    }

    @GetMapping("/staff")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF')")
    public ResponseEntity<ApiResponse<List<StaffDto>>> listStaff(
            @RequestParam(required = false) StaffType staffType
    ) {
        return ResponseEntity.ok(ApiResponse.ok(diagnosticService.listStaff(staffType)));
    }

    @GetMapping("/tests")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','BILLING','PATIENT')")
    public ResponseEntity<ApiResponse<PagedResponse<DiagnosticTestDto>>> listTests(
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) DiagnosticStatus status,
            @RequestParam(required = false) TestPriority priority,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id").descending());
        return ResponseEntity.ok(ApiResponse.ok(
                diagnosticService.listTests(patientId, status, priority, currentUser, pageable)
        ));
    }

    @PostMapping("/tests")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public ResponseEntity<ApiResponse<DiagnosticTestDto>> orderTest(
            @Valid @RequestBody CreateDiagnosticTestRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        DiagnosticTestDto ordered = diagnosticService.orderTest(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Diagnostic test ordered successfully", ordered));
    }

    @PatchMapping("/tests/{id:\\d+}/assign")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<DiagnosticTestDto>> assignStaff(
            @PathVariable Long id,
            @Valid @RequestBody AssignTestRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        DiagnosticTestDto assigned = diagnosticService.assignStaff(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Diagnostic test assigned", assigned));
    }

    @PatchMapping("/tests/{id:\\d+}/status")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<DiagnosticTestDto>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateDiagnosticStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        DiagnosticTestDto updated = diagnosticService.updateStatus(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Diagnostic test status updated", updated));
    }

    @PostMapping("/tests/{id:\\d+}/report")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<LabReportDto>> uploadReport(
            @PathVariable Long id,
            @Valid @RequestBody UploadLabReportRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        LabReportDto report = diagnosticService.uploadReport(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Lab report uploaded successfully", report));
    }

    @GetMapping("/tests/{id:\\d+}/report")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','PATIENT')")
    public ResponseEntity<ApiResponse<LabReportDto>> getReport(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(diagnosticService.getReportByTestId(id, currentUser)));
    }
}
