package com.luxspend.backend.transaction.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.transaction.PaymentMode;
import com.luxspend.backend.transaction.TransactionType;

public record TransactionResponse(
        UUID id,
        UUID accountId,
        UUID categoryId,
        TransactionType type,
        BigDecimal amount,
        String currency,
        String description,
        String merchant,
        LocalDate transactionDate,
        PaymentMode paymentMode,
        String notes,
        Instant createdAt
) {
}
