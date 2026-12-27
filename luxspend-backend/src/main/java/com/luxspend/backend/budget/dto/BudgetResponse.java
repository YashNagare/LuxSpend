package com.luxspend.backend.budget.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record BudgetResponse(
        UUID id,
        LocalDate monthStart,
        LocalDate monthEnd,
        BigDecimal totalLimit,
        BigDecimal totalSpent,
        BigDecimal remaining,
        BigDecimal spentPercent,
        String currency,
        List<BudgetCategoryLimitResponse> categoryLimits,
        Instant createdAt,
        Instant updatedAt,
        Instant archivedAt
) {
}
