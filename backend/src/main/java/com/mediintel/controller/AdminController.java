package com.mediintel.controller;

import com.mediintel.dto.ApiResponse;
import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.admin.AuditLogDto;
import com.mediintel.dto.admin.SystemSettingDto;
import com.mediintel.dto.admin.UpsertSettingRequest;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.service.SystemSettingService;
import com.mediintel.util.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class AdminController {

    private final SystemSettingService settingService;

    public AdminController(SystemSettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping("/api/audit-logs")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PagedResponse<AuditLogDto>>> getAuditLogs(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String userRole,
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ResponseEntity.ok(ApiResponse.ok(settingService.searchAuditLogs(entityType, userRole, action, pageable)));
    }

    @GetMapping("/api/settings")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<SystemSettingDto>>> listSettings() {
        return ResponseEntity.ok(ApiResponse.ok(settingService.listSettings()));
    }

    @PutMapping("/api/settings")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SystemSettingDto>> upsertSetting(
            @Valid @RequestBody UpsertSettingRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        SystemSettingDto saved = settingService.upsertSetting(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Setting saved successfully", saved));
    }
}
