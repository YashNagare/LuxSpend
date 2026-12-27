package com.luxspend.backend.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CashFlowResponse(
        LocalDate from,
        LocalDate to,
        String currency,
        List<Month> months
) {
    public record Month(LocalDate monthStart, BigDecimal income, BigDecimal expenses, BigDecimal netSavings) {
    }
}
