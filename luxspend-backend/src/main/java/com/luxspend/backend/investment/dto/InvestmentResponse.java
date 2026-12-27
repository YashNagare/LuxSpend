package com.luxspend.backend.investment.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.investment.InvestmentAssetType;

public record InvestmentResponse(
        UUID id,
        InvestmentAssetType assetType,
        String name,
        LocalDate purchaseDate,
        BigDecimal investedAmount,
        BigDecimal units,
        BigDecimal currentValue,
        LocalDate valuationDate,
        BigDecimal profitLoss,
        BigDecimal roiPercent,
        String currency,
        Instant createdAt,
        Instant updatedAt,
        Instant archivedAt
) {
}
