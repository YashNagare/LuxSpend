ALTER TABLE accounts
    ADD CONSTRAINT uq_accounts_id_user UNIQUE (id, user_id);

CREATE TABLE transactions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    account_id UUID NOT NULL,
    category_id UUID NOT NULL,
    transaction_type VARCHAR(8) NOT NULL CHECK (transaction_type IN ('INCOME', 'EXPENSE')),
    amount NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    description VARCHAR(200) NOT NULL,
    merchant VARCHAR(150),
    transaction_date DATE NOT NULL,
    payment_mode VARCHAR(20) CHECK (
        payment_mode IS NULL OR payment_mode IN ('CASH', 'UPI', 'CARD', 'BANK_TRANSFER', 'OTHER')
    ),
    notes VARCHAR(2000),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR' CHECK (currency = 'INR'),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT fk_transactions_account_owner
        FOREIGN KEY (account_id, user_id) REFERENCES accounts (id, user_id),
    CONSTRAINT fk_transactions_category_owner
        FOREIGN KEY (category_id, user_id) REFERENCES categories (id, user_id)
);

CREATE INDEX idx_transactions_user_date
    ON transactions (user_id, transaction_date DESC)
    WHERE archived_at IS NULL;
CREATE INDEX idx_transactions_user_type_date
    ON transactions (user_id, transaction_type, transaction_date DESC)
    WHERE archived_at IS NULL;
CREATE INDEX idx_transactions_user_account_date
    ON transactions (user_id, account_id, transaction_date DESC)
    WHERE archived_at IS NULL;
CREATE INDEX idx_transactions_user_category_date
    ON transactions (user_id, category_id, transaction_date DESC)
    WHERE archived_at IS NULL;
