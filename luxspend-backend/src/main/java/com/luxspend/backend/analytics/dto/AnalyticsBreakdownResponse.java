package com.luxspend.backend.analytics.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.luxspend.backend.transaction.TransactionType;

public record AnalyticsBreakdownResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public record CategoryItem(UUID categoryId, String name, TransactionType type, BigDecimal amount) {
    }

    public record AccountItem(UUID accountId, String name, TransactionType type, BigDecimal amount) {
    }

    public record PaymentModeItem(String paymentMode, TransactionType type, BigDecimal amount) {
    }

    public record MerchantItem(String merchant, BigDecimal amount, long transactionCount) {
    }
}
