package com.luxspend.backend.transaction.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.transaction.PaymentMode;
import com.luxspend.backend.transaction.TransactionType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record TransactionRequest(
        @NotNull UUID accountId,
        @NotNull UUID categoryId,
        @NotNull TransactionType type,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
        @NotBlank @Size(max = 200) String description,
        @Size(max = 150) String merchant,
        @NotNull LocalDate transactionDate,
        PaymentMode paymentMode,
        @Size(max = 2000) String notes
) {
}
