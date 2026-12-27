package com.luxspend.backend.goal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.goal.GoalContributionType;

public record GoalContributionResponse(
        UUID id,
        GoalContributionType type,
        BigDecimal amount,
        LocalDate contributionDate,
        String description,
        Instant createdAt
) {
}
