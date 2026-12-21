package com.mediintel.controller;

import com.mediintel.dto.ApiResponse;
import com.mediintel.dto.resource.AllocateResourceRequest;
import com.mediintel.dto.resource.BedRecommendationDto;
import com.mediintel.dto.resource.DoctorRecommendationDto;
import com.mediintel.dto.resource.SchedulerRunSummaryDto;
import com.mediintel.entity.SeverityLevel;
import com.mediintel.scheduler.HospitalOperationalScheduler;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.service.ResourceOptimizationService;
import com.mediintel.util.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/resources")
public class ResourceController {

    private final ResourceOptimizationService resourceOptimizationService;
    private final HospitalOperationalScheduler operationalScheduler;

    public ResourceController(
            ResourceOptimizationService resourceOptimizationService,
            HospitalOperationalScheduler operationalScheduler
    ) {
        this.resourceOptimizationService = resourceOptimizationService;
        this.operationalScheduler = operationalScheduler;
    }

    @PostMapping("/allocate")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<Object>> allocateResource(
            @Valid @RequestBody AllocateResourceRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        Object result = resourceOptimizationService.allocateResource(
                request, actor, RequestUtils.extractClientIp(httpRequest)
        );
        return ResponseEntity.ok(ApiResponse.ok("Resource allocated safely", result));
    }

    @GetMapping("/recommend-bed")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF')")
    public ResponseEntity<ApiResponse<BedRecommendationDto>> recommendBed(
            @RequestParam(required = false) Long preferredWardId,
            @RequestParam(defaultValue = "MEDIUM") SeverityLevel severity
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                resourceOptimizationService.recommendOptimalBed(preferredWardId, severity)
        ));
    }

    @GetMapping("/recommend-doctor")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','PATIENT')")
    public ResponseEntity<ApiResponse<List<DoctorRecommendationDto>>> recommendDoctors(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                resourceOptimizationService.recommendDoctorsForDepartment(departmentId, date)
        ));
    }

    @PostMapping("/run-alerts")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SchedulerRunSummaryDto>> runScheduledAlertsNow() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Operational alerts executed with deduplication",
                operationalScheduler.runAllOperationalChecks()
        ));
    }
}
