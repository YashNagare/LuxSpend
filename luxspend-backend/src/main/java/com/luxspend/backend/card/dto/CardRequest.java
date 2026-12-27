package com.luxspend.backend.card.dto;

import java.math.BigDecimal;

import com.luxspend.backend.card.CardType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CardRequest(
        @NotBlank @Size(max = 100) String issuer,
        @NotBlank @Size(max = 100) String nickname,
        @NotNull CardType cardType,
        @Pattern(regexp = "\\d{4}") String lastFourDigits,
        @Min(1) @Max(31) Integer billingCycleDay,
        @Min(1) @Max(31) Integer dueDayOfMonth,
        @Positive @Digits(integer = 17, fraction = 2) BigDecimal creditLimit,
        @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal outstandingAmount
) {
}
