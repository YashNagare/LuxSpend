package com.luxspend.backend.support.dto;

import java.time.Instant;
import java.util.UUID;

import com.luxspend.backend.support.SupportTicketStatus;

public record SupportTicketResponse(
        UUID id,
        String subject,
        String message,
        SupportTicketStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
