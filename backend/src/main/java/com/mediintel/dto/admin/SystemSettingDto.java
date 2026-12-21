package com.mediintel.dto.admin;

import com.mediintel.entity.SystemSetting;

import java.time.Instant;

public record SystemSettingDto(
        Long id,
        String settingKey,
        String settingValue,
        String description,
        Instant updatedAt
) {
    public static SystemSettingDto from(SystemSetting s) {
        return new SystemSettingDto(
                s.getId(),
                s.getSettingKey(),
                s.getSettingValue(),
                s.getDescription(),
                s.getUpdatedAt()
        );
    }
}
