package com.mediintel.controller;

import com.mediintel.dto.ApiResponse;
import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.admission.AdmissionDto;
import com.mediintel.dto.admission.AdmitPatientRequest;
import com.mediintel.dto.admission.DischargePatientRequest;
import com.mediintel.entity.AdmissionStatus;
import com.mediintel.entity.SeverityLevel;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.service.AdmissionService;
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

@RestController
@RequestMapping("/api/admissions")
public class AdmissionController {

    private final AdmissionService admissionService;

    public AdmissionController(AdmissionService admissionService) {
        this.admissionService = admissionService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','BILLING','PATIENT')")
    public ResponseEntity<ApiResponse<PagedResponse<AdmissionDto>>> listAdmissions(
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) Long wardId,
            @RequestParam(required = false) AdmissionStatus status,
            @RequestParam(required = false) SeverityLevel severity,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id").descending());
        return ResponseEntity.ok(ApiResponse.ok(
                admissionService.listAdmissions(patientId, wardId, status, severity, currentUser, pageable)
        ));
    }

    @GetMapping("/{id:\\d+}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','BILLING','PATIENT')")
    public ResponseEntity<ApiResponse<AdmissionDto>> getAdmissionById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(admissionService.getAdmissionById(id, currentUser)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF','DOCTOR')")
    public ResponseEntity<ApiResponse<AdmissionDto>> admitPatient(
            @Valid @RequestBody AdmitPatientRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        AdmissionDto admitted = admissionService.admitPatient(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Patient admitted successfully", admitted));
    }

    @PostMapping("/{id:\\d+}/discharge")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF','DOCTOR')")
    public ResponseEntity<ApiResponse<AdmissionDto>> dischargePatient(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) DischargePatientRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        AdmissionDto discharged = admissionService.dischargePatient(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Patient discharged and bed released", discharged));
    }
}
