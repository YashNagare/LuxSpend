package com.luxspend.backend.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AnalyticsOverviewResponse(
        LocalDate from,
        LocalDate to,
        String currency,
        BigDecimal income,
        BigDecimal expenses,
        BigDecimal netSavings,
        LocalDate previousFrom,
        LocalDate previousTo,
        BigDecimal previousIncome,
        BigDecimal previousExpenses,
        BigDecimal incomeChangePercent,
        BigDecimal expenseChangePercent
) {
}
