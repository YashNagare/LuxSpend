package com.luxspend.backend.investment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateInvestmentValuationRequest(
        @NotNull LocalDate valuationDate,
        @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal currentValue,
        @Positive @Digits(integer = 17, fraction = 2) BigDecimal investedAmount
) {
}
