package com.luxspend.backend.subscription.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.luxspend.backend.subscription.BillingFrequency;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SubscriptionRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
        @NotNull BillingFrequency frequency,
        @NotNull LocalDate startDate,
        @NotNull LocalDate firstDueDate
) {
}
