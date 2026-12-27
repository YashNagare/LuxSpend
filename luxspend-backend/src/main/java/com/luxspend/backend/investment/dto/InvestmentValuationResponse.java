package com.luxspend.backend.investment.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InvestmentValuationResponse(
        UUID id,
        LocalDate valuationDate,
        BigDecimal investedAmount,
        BigDecimal currentValue,
        BigDecimal profitLoss,
        BigDecimal roiPercent,
        Instant createdAt,
        Instant updatedAt
) {
}
