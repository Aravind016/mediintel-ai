package com.mediintel.controller;

import com.mediintel.dto.ApiResponse;
import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.equipment.*;
import com.mediintel.entity.EquipmentStatus;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.service.EquipmentService;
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
@RequestMapping("/api/equipment")
public class EquipmentController {

    private final EquipmentService equipmentService;

    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF')")
    public ResponseEntity<ApiResponse<PagedResponse<EquipmentDto>>> listEquipment(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) EquipmentStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id").ascending());
        return ResponseEntity.ok(ApiResponse.ok(equipmentService.listEquipment(departmentId, status, search, pageable)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<EquipmentDto>> registerEquipment(
            @Valid @RequestBody CreateEquipmentRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        EquipmentDto created = equipmentService.registerEquipment(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Equipment registered successfully", created));
    }

    @PatchMapping("/{id:\\d+}/status")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<EquipmentDto>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateEquipmentStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        EquipmentDto updated = equipmentService.updateStatus(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Equipment status updated", updated));
    }

    @PostMapping("/{id:\\d+}/allocate")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<EquipmentAllocationDto>> allocateEquipment(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) AllocateEquipmentRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        EquipmentAllocationDto allocated = equipmentService.allocateEquipment(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Equipment allocated successfully", allocated));
    }

    @PostMapping("/{id:\\d+}/return")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<EquipmentAllocationDto>> returnEquipment(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        EquipmentAllocationDto returned = equipmentService.returnEquipment(id, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Equipment returned successfully", returned));
    }

    @GetMapping("/{id:\\d+}/allocations")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ApiResponse<List<EquipmentAllocationDto>>> getAllocationHistory(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(equipmentService.getAllocationHistory(id)));
    }
}
