package com.luxspend.backend.goal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.goal.GoalStatus;

public record GoalResponse(
        UUID id,
        String name,
        BigDecimal targetAmount,
        LocalDate targetDate,
        BigDecimal savedAmount,
        BigDecimal remainingAmount,
        BigDecimal progressPercent,
        GoalStatus status,
        String currency,
        Instant createdAt,
        Instant updatedAt,
        Instant archivedAt
) {
}
