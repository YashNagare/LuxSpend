package com.luxspend.backend.budget.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateBudgetRequest(
        @NotNull LocalDate monthStart,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal totalLimit,
        @NotNull @Valid List<BudgetCategoryLimitRequest> categoryLimits
) {
}
