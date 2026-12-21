package com.mediintel.repository;

import com.mediintel.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:entityType IS NULL OR UPPER(a.entityType) = UPPER(:entityType))
              AND (:userRole IS NULL OR UPPER(a.userRole) = UPPER(:userRole))
              AND (:action IS NULL OR LOWER(a.action) LIKE LOWER(CONCAT('%', :action, '%')))
            ORDER BY a.createdAt DESC, a.id DESC
            """)
    Page<AuditLog> searchLogs(
            @Param("entityType") String entityType,
            @Param("userRole") String userRole,
            @Param("action") String action,
            Pageable pageable
    );
}
