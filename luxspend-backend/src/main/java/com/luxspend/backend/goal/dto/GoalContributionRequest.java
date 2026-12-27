package com.luxspend.backend.goal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.luxspend.backend.goal.GoalContributionType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record GoalContributionRequest(
        @NotNull GoalContributionType type,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
        @NotNull LocalDate contributionDate,
        @Size(max = 200) String description
) {
}
