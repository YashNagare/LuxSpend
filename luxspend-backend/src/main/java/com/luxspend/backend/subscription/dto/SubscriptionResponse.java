package com.luxspend.backend.subscription.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.subscription.BillingFrequency;
import com.luxspend.backend.subscription.SubscriptionStatus;

public record SubscriptionResponse(
        UUID id,
        String name,
        BigDecimal amount,
        BillingFrequency frequency,
        LocalDate startDate,
        LocalDate firstDueDate,
        LocalDate nextDueDate,
        SubscriptionStatus status,
        String currency,
        Instant createdAt,
        Instant updatedAt,
        Instant archivedAt
) {
}
