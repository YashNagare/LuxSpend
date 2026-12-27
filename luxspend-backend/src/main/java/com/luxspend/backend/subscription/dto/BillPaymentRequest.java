package com.luxspend.backend.subscription.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.luxspend.backend.transaction.PaymentMode;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record BillPaymentRequest(
        @NotNull UUID accountId,
        @NotNull UUID categoryId,
        @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
        LocalDate paymentDate,
        PaymentMode paymentMode
) {
}
