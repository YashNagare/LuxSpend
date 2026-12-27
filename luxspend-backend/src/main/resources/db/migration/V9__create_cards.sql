CREATE TABLE cards (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    issuer VARCHAR(100) NOT NULL,
    nickname VARCHAR(100) NOT NULL,
    card_type VARCHAR(10) NOT NULL CHECK (card_type IN ('DEBIT', 'CREDIT')),
    last_four_digits CHAR(4) CHECK (
        last_four_digits IS NULL OR last_four_digits ~ '^[0-9]{4}$'
    ),
    billing_cycle_day SMALLINT,
    due_day_of_month SMALLINT,
    credit_limit NUMERIC(19, 2),
    outstanding_amount NUMERIC(19, 2),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR' CHECK (currency = 'INR'),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT ck_cards_type_fields CHECK (
        (
            card_type = 'CREDIT'
            AND billing_cycle_day IS NOT NULL
            AND billing_cycle_day BETWEEN 1 AND 31
            AND due_day_of_month IS NOT NULL
            AND due_day_of_month BETWEEN 1 AND 31
            AND credit_limit IS NOT NULL
            AND credit_limit > 0
            AND outstanding_amount IS NOT NULL
            AND outstanding_amount >= 0
        )
        OR (
            card_type = 'DEBIT'
            AND billing_cycle_day IS NULL
            AND due_day_of_month IS NULL
            AND credit_limit IS NULL
            AND outstanding_amount IS NULL
        )
    ),
    CONSTRAINT uq_cards_id_user UNIQUE (id, user_id)
);

CREATE INDEX idx_cards_user_active_nickname
    ON cards (user_id, nickname)
    WHERE archived_at IS NULL;
