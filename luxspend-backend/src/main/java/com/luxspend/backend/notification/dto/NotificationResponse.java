package com.luxspend.backend.notification.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.notification.NotificationType;

public record NotificationResponse(
        UUID id,
        NotificationType type,
        String title,
        String message,
        UUID billId,
        UUID cardId,
        LocalDate dueDate,
        Instant createdAt,
        Instant readAt,
        Instant dismissedAt
) {
}
