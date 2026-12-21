package com.mediintel.controller;

import com.mediintel.dto.ApiResponse;
import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.patient.CreatePatientRequest;
import com.mediintel.dto.patient.PatientDto;
import com.mediintel.dto.patient.UpdateMyPatientProfileRequest;
import com.mediintel.dto.patient.UpdatePatientRequest;
import com.mediintel.entity.Gender;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.service.PatientService;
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

import java.util.Set;

@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("id", "patientCode", "age", "gender", "bloodGroup", "createdAt");

    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','BILLING')")
    public ResponseEntity<ApiResponse<PagedResponse<PatientDto>>> listPatients(
            @RequestParam(required = false) Gender gender,
            @RequestParam(required = false) String bloodGroup,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean assignedOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        String safeSort = ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "id";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(direction, safeSort));

        return ResponseEntity.ok(ApiResponse.ok(
                patientService.listPatients(gender, bloodGroup, search, assignedOnly, currentUser, pageable)
        ));
    }

    @GetMapping("/{id:\\d+}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','BILLING','PATIENT')")
    public ResponseEntity<ApiResponse<PatientDto>> getPatientById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(patientService.getPatientById(id, currentUser)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<PatientDto>> registerPatient(
            @Valid @RequestBody CreatePatientRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        PatientDto created = patientService.registerPatientByStaff(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Patient registered successfully", created));
    }

    @PutMapping("/{id:\\d+}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<PatientDto>> updatePatient(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePatientRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        PatientDto updated = patientService.updatePatient(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Patient updated successfully", updated));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<ApiResponse<PatientDto>> getMyProfile(
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(patientService.getMyPatientProfile(currentUser)));
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('PATIENT')")
    public ResponseEntity<ApiResponse<PatientDto>> updateMyProfile(
            @Valid @RequestBody UpdateMyPatientProfileRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        PatientDto updated = patientService.updateMyPatientProfile(currentUser, request, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Patient profile updated successfully", updated));
    }
}
