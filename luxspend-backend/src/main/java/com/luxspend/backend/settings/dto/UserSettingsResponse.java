package com.luxspend.backend.settings.dto;

import java.util.UUID;

import com.luxspend.backend.settings.DateFormat;
import com.luxspend.backend.settings.Theme;
import com.luxspend.backend.transaction.PaymentMode;

public record UserSettingsResponse(
        Theme theme,
        DateFormat dateFormat,
        UUID defaultAccountId,
        PaymentMode defaultPaymentMode,
        String currency,
        String timezone
) {
}
