package com.luxspend.backend.investment.dto;

import java.math.BigDecimal;
import java.util.List;

public record InvestmentSummaryResponse(
        String currency,
        long positionCount,
        BigDecimal investedAmount,
        BigDecimal currentValue,
        BigDecimal profitLoss,
        BigDecimal roiPercent,
        List<InvestmentTypeBreakdown> byAssetType
) {
}
