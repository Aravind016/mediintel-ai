package com.mediintel.dto.notification;

import com.mediintel.entity.DeliveryStatus;
import com.mediintel.entity.Notification;
import com.mediintel.entity.NotificationChannel;

import java.time.Instant;
import java.time.LocalDateTime;

public record NotificationDto(
        Long id,
        Long recipientUserId,
        String recipientRole,
        String title,
        String message,
        String alertType,
        NotificationChannel channel,
        DeliveryStatus deliveryStatus,
        Boolean isRead,
        String errorMessage,
        LocalDateTime sentAt,
        Instant createdAt
) {
    public static NotificationDto from(Notification n) {
        return new NotificationDto(
                n.getId(),
                n.getRecipientUser() != null ? n.getRecipientUser().getId() : null,
                n.getRecipientRole(),
                n.getTitle(),
                n.getMessage(),
                n.getAlertType(),
                n.getChannel(),
                n.getDeliveryStatus(),
                n.getIsRead(),
                n.getErrorMessage(),
                n.getSentAt(),
                n.getCreatedAt()
        );
    }
}
