package com.luxspend.backend.investment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.luxspend.backend.investment.InvestmentAssetType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateInvestmentRequest(
        @NotNull InvestmentAssetType assetType,
        @NotBlank @Size(max = 150) String name,
        @NotNull LocalDate purchaseDate,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal investedAmount,
        @Positive @Digits(integer = 13, fraction = 6) BigDecimal units,
        @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal currentValue,
        @NotNull LocalDate valuationDate
) {
}
