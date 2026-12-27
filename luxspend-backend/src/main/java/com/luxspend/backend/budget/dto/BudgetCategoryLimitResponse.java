package com.luxspend.backend.budget.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record BudgetCategoryLimitResponse(
        UUID categoryId,
        String categoryName,
        BigDecimal limit,
        BigDecimal spent,
        BigDecimal remaining,
        BigDecimal spentPercent
) {
}
