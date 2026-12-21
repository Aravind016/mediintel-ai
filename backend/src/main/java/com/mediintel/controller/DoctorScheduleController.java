package com.mediintel.controller;

import com.mediintel.dto.ApiResponse;
import com.mediintel.dto.schedule.*;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.service.DoctorScheduleService;
import com.mediintel.util.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/doctor-schedules")
public class DoctorScheduleController {

    private final DoctorScheduleService scheduleService;

    public DoctorScheduleController(DoctorScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @GetMapping("/doctor/{doctorId:\\d+}")
    public ResponseEntity<ApiResponse<List<DoctorScheduleDto>>> getDoctorSchedules(@PathVariable Long doctorId) {
        return ResponseEntity.ok(ApiResponse.ok(scheduleService.getDoctorSchedules(doctorId)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public ResponseEntity<ApiResponse<DoctorScheduleDto>> createSchedule(
            @Valid @RequestBody SaveDoctorScheduleRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        DoctorScheduleDto created = scheduleService.createSchedule(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Schedule created successfully", created));
    }

    @PutMapping("/{id:\\d+}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public ResponseEntity<ApiResponse<DoctorScheduleDto>> updateSchedule(
            @PathVariable Long id,
            @Valid @RequestBody SaveDoctorScheduleRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        DoctorScheduleDto updated = scheduleService.updateSchedule(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Schedule updated successfully", updated));
    }

    @DeleteMapping("/{id:\\d+}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public ResponseEntity<ApiResponse<Void>> deleteSchedule(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        scheduleService.deleteSchedule(id, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Schedule deleted successfully", null));
    }

    @GetMapping("/doctor/{doctorId:\\d+}/leaves")
    public ResponseEntity<ApiResponse<List<DoctorLeaveDto>>> getDoctorLeaves(@PathVariable Long doctorId) {
        return ResponseEntity.ok(ApiResponse.ok(scheduleService.getDoctorLeaves(doctorId)));
    }

    @PostMapping("/leaves")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public ResponseEntity<ApiResponse<DoctorLeaveDto>> createLeave(
            @Valid @RequestBody CreateDoctorLeaveRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        DoctorLeaveDto created = scheduleService.createLeave(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Leave registered successfully", created));
    }

    @PatchMapping("/leaves/{leaveId:\\d+}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public ResponseEntity<ApiResponse<DoctorLeaveDto>> cancelLeave(
            @PathVariable Long leaveId,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        DoctorLeaveDto cancelled = scheduleService.cancelLeave(leaveId, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Leave cancelled successfully", cancelled));
    }

    @GetMapping("/doctor/{doctorId:\\d+}/slots")
    public ResponseEntity<ApiResponse<DoctorSlotsResponse>> getAvailableSlots(
            @PathVariable Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(ApiResponse.ok(scheduleService.getAvailableSlots(doctorId, date)));
    }
}
