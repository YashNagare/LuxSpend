package com.luxspend.backend.insight.dto;

import java.math.BigDecimal;

public record InsightResponse(
        String code,
        String title,
        String description,
        BigDecimal amount,
        BigDecimal percent
) {
}
