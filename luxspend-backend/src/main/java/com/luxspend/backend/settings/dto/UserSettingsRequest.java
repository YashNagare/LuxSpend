package com.luxspend.backend.settings.dto;

import java.util.UUID;

import com.luxspend.backend.settings.DateFormat;
import com.luxspend.backend.settings.Theme;
import com.luxspend.backend.transaction.PaymentMode;
import jakarta.validation.constraints.NotNull;

public record UserSettingsRequest(
        @NotNull Theme theme,
        @NotNull DateFormat dateFormat,
        UUID defaultAccountId,
        PaymentMode defaultPaymentMode
) {
}
