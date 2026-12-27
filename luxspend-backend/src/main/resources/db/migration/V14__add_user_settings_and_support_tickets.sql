CREATE TABLE user_settings (
    user_id UUID PRIMARY KEY REFERENCES users (id),
    theme VARCHAR(10) NOT NULL CHECK (theme IN ('LIGHT', 'DARK', 'SYSTEM')),
    date_format VARCHAR(20) NOT NULL CHECK (date_format IN ('ISO', 'DAY_MONTH_YEAR', 'MONTH_DAY_YEAR')),
    default_account_id UUID,
    default_payment_mode VARCHAR(20) CHECK (
        default_payment_mode IS NULL
        OR default_payment_mode IN ('CASH', 'UPI', 'CARD', 'BANK_TRANSFER', 'OTHER')
    ),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_user_settings_default_account_owner
        FOREIGN KEY (default_account_id, user_id) REFERENCES accounts (id, user_id)
);

CREATE TABLE support_tickets (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    subject VARCHAR(150) NOT NULL,
    message VARCHAR(5000) NOT NULL,
    status VARCHAR(10) NOT NULL CHECK (status IN ('OPEN', 'CLOSED')),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_support_tickets_id_user UNIQUE (id, user_id)
);

CREATE INDEX idx_support_tickets_user_created
    ON support_tickets (user_id, created_at DESC);
