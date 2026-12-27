package com.luxspend.backend.subscription.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.subscription.BillStatus;

public record BillResponse(
        UUID id,
        UUID subscriptionId,
        String subscriptionName,
        LocalDate dueDate,
        BigDecimal expectedAmount,
        BigDecimal paidAmount,
        BillStatus status,
        UUID transactionId,
        Instant createdAt,
        Instant archivedAt
) {
}
