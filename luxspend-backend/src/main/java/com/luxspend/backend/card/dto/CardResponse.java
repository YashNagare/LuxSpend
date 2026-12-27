package com.luxspend.backend.card.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.card.CardType;

public record CardResponse(
        UUID id,
        String issuer,
        String nickname,
        CardType cardType,
        String lastFourDigits,
        Integer billingCycleDay,
        Integer dueDayOfMonth,
        LocalDate nextDueDate,
        BigDecimal creditLimit,
        BigDecimal outstandingAmount,
        BigDecimal utilizationPercent,
        String currency,
        Instant createdAt,
        Instant updatedAt,
        Instant archivedAt
) {
}
