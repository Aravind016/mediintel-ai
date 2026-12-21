package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.admin.AuditLogDto;
import com.mediintel.dto.admin.SystemSettingDto;
import com.mediintel.dto.admin.UpsertSettingRequest;
import com.mediintel.entity.SystemSetting;
import com.mediintel.entity.User;
import com.mediintel.repository.AuditLogRepository;
import com.mediintel.repository.SystemSettingRepository;
import com.mediintel.repository.UserRepository;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.util.RequestUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SystemSettingService {

    private final SystemSettingRepository settingRepository;
    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public SystemSettingService(
            SystemSettingRepository settingRepository,
            AuditLogRepository auditLogRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.settingRepository = settingRepository;
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<SystemSettingDto> listSettings() {
        return settingRepository.findAllByOrderBySettingKeyAsc().stream()
                .map(SystemSettingDto::from)
                .toList();
    }

    @Transactional
    public SystemSettingDto upsertSetting(UpsertSettingRequest request, CustomUserDetails actor, String ipAddress) {
        String key = request.settingKey().trim().toUpperCase();
        SystemSetting setting = settingRepository.findBySettingKeyIgnoreCase(key)
                .orElseGet(SystemSetting::new);

        User updater = userRepository.findById(actor.getUserId()).orElse(null);
        setting.setSettingKey(key);
        setting.setSettingValue(request.settingValue().trim());
        if (request.description() != null) {
            setting.setDescription(RequestUtils.trimToNull(request.description()));
        }
        setting.setUpdatedByUser(updater);
        SystemSetting saved = settingRepository.save(setting);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPSERT_SETTING",
                "SYSTEM_SETTING",
                String.valueOf(saved.getId()),
                "Set " + saved.getSettingKey() + "=" + saved.getSettingValue(),
                ipAddress
        );
        return SystemSettingDto.from(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<AuditLogDto> searchAuditLogs(
            String entityType,
            String userRole,
            String action,
            Pageable pageable
    ) {
        Page<AuditLogDto> page = auditLogRepository.searchLogs(
                RequestUtils.trimToNull(entityType),
                RequestUtils.trimToNull(userRole),
                RequestUtils.trimToNull(action),
                pageable
        ).map(AuditLogDto::from);
        return PagedResponse.from(page);
    }
}
