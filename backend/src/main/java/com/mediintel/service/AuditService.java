package com.mediintel.service;

import com.mediintel.entity.AuditLog;
import com.mediintel.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void log(
            Long userId,
            String userEmail,
            String userRole,
            String action,
            String entityType,
            String entityId,
            String details,
            String ipAddress
    ) {
        AuditLog entry = new AuditLog();
        entry.setUserId(userId);
        entry.setUserEmail(userEmail);
        entry.setUserRole(userRole);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(details);
        entry.setIpAddress(ipAddress);
        auditLogRepository.save(entry);
    }
}
