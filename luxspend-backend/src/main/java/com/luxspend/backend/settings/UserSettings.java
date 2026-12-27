package com.luxspend.backend.settings;

import java.time.Instant;
import java.util.UUID;

import com.luxspend.backend.transaction.PaymentMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_settings")
public class UserSettings {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Theme theme;

    @Enumerated(EnumType.STRING)
    @Column(name = "date_format", nullable = false, length = 20)
    private DateFormat dateFormat;

    @Column(name = "default_account_id")
    private UUID defaultAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_payment_mode", length = 20)
    private PaymentMode defaultPaymentMode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserSettings() {
    }

    public UserSettings(
            UUID userId,
            Theme theme,
            DateFormat dateFormat,
            UUID defaultAccountId,
            PaymentMode defaultPaymentMode
    ) {
        this.userId = userId;
        this.theme = theme;
        this.dateFormat = dateFormat;
        this.defaultAccountId = defaultAccountId;
        this.defaultPaymentMode = defaultPaymentMode;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void update(Theme theme, DateFormat dateFormat, UUID defaultAccountId, PaymentMode defaultPaymentMode) {
        this.theme = theme;
        this.dateFormat = dateFormat;
        this.defaultAccountId = defaultAccountId;
        this.defaultPaymentMode = defaultPaymentMode;
    }

    public UUID getUserId() {
        return userId;
    }

    public Theme getTheme() {
        return theme;
    }

    public DateFormat getDateFormat() {
        return dateFormat;
    }

    public UUID getDefaultAccountId() {
        return defaultAccountId;
    }

    public PaymentMode getDefaultPaymentMode() {
        return defaultPaymentMode;
    }
}
