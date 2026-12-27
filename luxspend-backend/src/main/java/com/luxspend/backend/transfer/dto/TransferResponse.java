package com.luxspend.backend.transfer.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TransferResponse(
        UUID id,
        UUID sourceAccountId,
        UUID destinationAccountId,
        BigDecimal amount,
        String currency,
        LocalDate transferDate,
        String description,
        Instant createdAt,
        Instant archivedAt
) {
}
