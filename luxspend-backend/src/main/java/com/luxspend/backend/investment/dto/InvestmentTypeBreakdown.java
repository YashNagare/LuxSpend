package com.luxspend.backend.investment.dto;

import java.math.BigDecimal;

import com.luxspend.backend.investment.InvestmentAssetType;

public record InvestmentTypeBreakdown(
        InvestmentAssetType assetType,
        long positionCount,
        BigDecimal investedAmount,
        BigDecimal currentValue,
        BigDecimal profitLoss,
        BigDecimal roiPercent
) {
}
