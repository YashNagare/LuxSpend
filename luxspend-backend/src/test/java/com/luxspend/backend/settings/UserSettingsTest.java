package com.luxspend.backend.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.Instant;
import java.util.UUID;

import com.luxspend.backend.transaction.PaymentMode;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class UserSettingsTest {

    @Test
    void updateChangesPreferencesAndLifecycleCallbacksMaintainTimestamps() {
        UUID userId = UUID.randomUUID();
        UUID defaultAccountId = UUID.randomUUID();
        UserSettings settings = new UserSettings(
                userId,
                Theme.SYSTEM,
                DateFormat.ISO,
                null,
                null
        );

        settings.onCreate();
        Instant createdAt = (Instant) ReflectionTestUtils.getField(settings, "createdAt");
        Instant initialUpdatedAt = (Instant) ReflectionTestUtils.getField(settings, "updatedAt");
        settings.update(Theme.DARK, DateFormat.DAY_MONTH_YEAR, defaultAccountId, PaymentMode.UPI);
        settings.onUpdate();

        Instant updatedAt = (Instant) ReflectionTestUtils.getField(settings, "updatedAt");
        assertEquals(createdAt, initialUpdatedAt);
        assertNotNull(createdAt);
        assertFalse(updatedAt.isBefore(createdAt));
        assertEquals(userId, settings.getUserId());
        assertEquals(Theme.DARK, settings.getTheme());
        assertEquals(DateFormat.DAY_MONTH_YEAR, settings.getDateFormat());
        assertEquals(defaultAccountId, settings.getDefaultAccountId());
        assertEquals(PaymentMode.UPI, settings.getDefaultPaymentMode());
    }
}
