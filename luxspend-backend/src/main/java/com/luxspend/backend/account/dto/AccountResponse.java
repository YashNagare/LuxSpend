package com.luxspend.backend.account.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.luxspend.backend.account.AccountType;

public record AccountResponse(
        UUID id,
        String name,
        AccountType type,
        String institution,
        BigDecimal openingBalance,
        BigDecimal balance,
        String currency,
        Instant createdAt,
        Instant archivedAt
) {
}
