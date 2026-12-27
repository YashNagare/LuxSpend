package com.luxspend.backend.account.dto;

import java.math.BigDecimal;

import com.luxspend.backend.account.AccountType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateAccountRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull AccountType type,
        @Size(max = 100) String institution,
        @NotNull @Digits(integer = 17, fraction = 2) BigDecimal openingBalance
) {
}
