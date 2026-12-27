package com.luxspend.backend.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionFilter(
        TransactionType type,
        LocalDate from,
        LocalDate to,
        UUID categoryId,
        UUID accountId,
        PaymentMode paymentMode,
        String query,
        BigDecimal minimumAmount,
        BigDecimal maximumAmount
) {
}
