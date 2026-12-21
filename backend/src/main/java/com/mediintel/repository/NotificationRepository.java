package com.mediintel.repository;

import com.mediintel.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByDedupKey(String dedupKey);

    @Query("""
            SELECT n FROM Notification n
            WHERE (n.recipientUser.id = :userId OR (n.recipientUser IS NULL AND n.recipientRole = :role))
              AND (:unreadOnly = false OR n.isRead = false)
            ORDER BY n.createdAt DESC, n.id DESC
            """)
    Page<Notification> findForRecipient(
            @Param("userId") Long userId,
            @Param("role") String role,
            @Param("unreadOnly") boolean unreadOnly,
            Pageable pageable
    );
}
