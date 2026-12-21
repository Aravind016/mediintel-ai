package com.mediintel.controller;

import com.mediintel.dto.ApiResponse;
import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.bed.*;
import com.mediintel.entity.BedStatus;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.service.BedService;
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
public class BedController {

    private final BedService bedService;

    public BedController(BedService bedService) {
        this.bedService = bedService;
    }

    @GetMapping({ "/api/wards", "/api/beds/availability" })
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','BILLING')")
    public ResponseEntity<ApiResponse<List<WardAvailabilityDto>>> getWardAvailability() {
        return ResponseEntity.ok(ApiResponse.ok(bedService.getWardAvailability()));
    }

    @PostMapping("/api/wards")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<WardAvailabilityDto>> createWard(
            @Valid @RequestBody CreateWardRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        WardAvailabilityDto created = bedService.createWard(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Ward created successfully", created));
    }

    @GetMapping("/api/beds")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','BILLING')")
    public ResponseEntity<ApiResponse<PagedResponse<BedDto>>> listBeds(
            @RequestParam(required = false) Long wardId,
            @RequestParam(required = false) BedStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id").ascending());
        return ResponseEntity.ok(ApiResponse.ok(bedService.listBeds(wardId, status, pageable)));
    }

    @PostMapping("/api/beds")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<BedDto>> createBed(
            @Valid @RequestBody CreateBedRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        BedDto created = bedService.createBed(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Bed registered successfully", created));
    }

    @PatchMapping("/api/beds/{id:\\d+}/status")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<BedDto>> updateBedStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateBedStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        BedDto updated = bedService.updateBedStatus(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Bed status updated", updated));
    }

    @PostMapping("/api/beds/allocate")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<BedAllocationDto>> allocateBed(
            @Valid @RequestBody AllocateBedRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        BedAllocationDto allocated = bedService.allocateBed(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Bed allocated successfully", allocated));
    }

    @PostMapping("/api/beds/{id:\\d+}/release")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<BedAllocationDto>> releaseBed(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        BedAllocationDto released = bedService.releaseBed(id, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Bed released successfully", released));
    }
}
