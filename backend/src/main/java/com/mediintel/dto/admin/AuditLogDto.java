package com.mediintel.dto.admin;

import com.mediintel.entity.AuditLog;

import java.time.Instant;

public record AuditLogDto(
        Long id,
        Long userId,
        String userEmail,
        String userRole,
        String action,
        String entityType,
        String entityId,
        String details,
        String ipAddress,
        Instant createdAt
) {
    public static AuditLogDto from(AuditLog log) {
        return new AuditLogDto(
                log.getId(),
                log.getUserId(),
                log.getUserEmail(),
                log.getUserRole(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getDetails(),
                log.getIpAddress(),
                log.getCreatedAt()
        );
    }
}
