package com.mediintel.controller;

import com.mediintel.dto.ApiResponse;
import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.appointment.*;
import com.mediintel.entity.AppointmentStatus;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.service.AppointmentService;
import com.mediintel.util.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Set;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("id", "appointmentDate", "startTime", "status", "createdAt");

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','BILLING','PATIENT')")
    public ResponseEntity<ApiResponse<PagedResponse<AppointmentDto>>> listAppointments(
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "appointmentDate") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        String safeSort = ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "appointmentDate";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(direction, safeSort));

        return ResponseEntity.ok(ApiResponse.ok(
                appointmentService.listAppointments(patientId, doctorId, departmentId, status, fromDate, toDate, currentUser, pageable)
        ));
    }

    @GetMapping("/{id:\\d+}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','BILLING','PATIENT')")
    public ResponseEntity<ApiResponse<AppointmentDto>> getAppointmentById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(appointmentService.getAppointmentById(id, currentUser)));
    }

    @PostMapping({ "", "/book" })
    @PreAuthorize("hasAnyRole('ADMIN','STAFF','PATIENT')")
    public ResponseEntity<ApiResponse<AppointmentDto>> bookAppointment(
            @Valid @RequestBody BookAppointmentRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        AppointmentDto booked = appointmentService.bookAppointment(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Appointment booked successfully", booked));
    }

    @PatchMapping("/{id:\\d+}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF','PATIENT')")
    public ResponseEntity<ApiResponse<AppointmentDto>> cancelAppointment(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CancelAppointmentRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        AppointmentDto cancelled = appointmentService.cancelAppointment(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Appointment cancelled successfully", cancelled));
    }

    @PatchMapping("/{id:\\d+}/status")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','STAFF')")
    public ResponseEntity<ApiResponse<AppointmentDto>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAppointmentStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        AppointmentDto updated = appointmentService.updateAppointmentStatus(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Appointment status updated", updated));
    }
}
