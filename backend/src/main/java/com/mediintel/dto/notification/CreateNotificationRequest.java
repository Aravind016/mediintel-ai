package com.mediintel.dto.notification;

import com.mediintel.entity.NotificationChannel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateNotificationRequest(
        Long recipientUserId,

        @Size(max = 30)
        String recipientRole,

        @NotBlank(message = "Title is required")
        @Size(max = 180)
        String title,

        @NotBlank(message = "Message is required")
        @Size(max = 4000)
        String message,

        @NotBlank(message = "Alert type is required")
        @Size(max = 40)
        String alertType,

        NotificationChannel channel,

        @Size(max = 120)
        String dedupKey
) {
}
