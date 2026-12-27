CREATE TABLE subscriptions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    name VARCHAR(150) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    frequency VARCHAR(20) NOT NULL CHECK (
        frequency IN ('DAILY', 'WEEKLY', 'MONTHLY', 'QUARTERLY', 'HALF_YEARLY', 'YEARLY')
    ),
    start_date DATE NOT NULL,
    recurrence_anchor_date DATE NOT NULL,
    next_due_date DATE NOT NULL,
    status VARCHAR(10) NOT NULL CHECK (status IN ('ACTIVE', 'PAUSED', 'CANCELLED')),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR' CHECK (currency = 'INR'),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT ck_subscription_dates CHECK (
        start_date <= recurrence_anchor_date
        AND recurrence_anchor_date <= next_due_date
    ),
    CONSTRAINT uq_subscriptions_id_user UNIQUE (id, user_id)
);

CREATE INDEX idx_subscriptions_user_status_active
    ON subscriptions (user_id, status)
    WHERE archived_at IS NULL;

CREATE TABLE bills (
    id UUID PRIMARY KEY,
    subscription_id UUID NOT NULL,
    user_id UUID NOT NULL REFERENCES users (id),
    due_date DATE NOT NULL,
    expected_amount NUMERIC(19, 2) NOT NULL CHECK (expected_amount > 0),
    paid_amount NUMERIC(19, 2) CHECK (paid_amount IS NULL OR paid_amount > 0),
    payment_transaction_id UUID UNIQUE,
    payment_request_hash VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT ck_bill_payment_fields CHECK (
        (payment_transaction_id IS NULL AND paid_amount IS NULL AND payment_request_hash IS NULL)
        OR (
            payment_transaction_id IS NOT NULL
            AND paid_amount IS NOT NULL
            AND payment_request_hash IS NOT NULL
        )
    ),
    CONSTRAINT uq_bills_id_user UNIQUE (id, user_id),
    CONSTRAINT fk_bills_subscription_owner
        FOREIGN KEY (subscription_id, user_id) REFERENCES subscriptions (id, user_id),
    CONSTRAINT fk_bills_payment_transaction_owner
        FOREIGN KEY (payment_transaction_id, user_id) REFERENCES transactions (id, user_id)
);

CREATE UNIQUE INDEX ux_bills_subscription_due_active
    ON bills (subscription_id, due_date)
    WHERE archived_at IS NULL;
CREATE INDEX idx_bills_user_due_active
    ON bills (user_id, due_date)
    WHERE archived_at IS NULL;
