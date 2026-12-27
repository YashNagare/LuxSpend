ALTER TABLE transactions
    ADD CONSTRAINT uq_transactions_id_user UNIQUE (id, user_id);

CREATE TABLE transfers (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    source_account_id UUID NOT NULL,
    destination_account_id UUID NOT NULL,
    amount NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    transfer_date DATE NOT NULL,
    description VARCHAR(200) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR' CHECK (currency = 'INR'),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT ck_transfer_distinct_accounts CHECK (source_account_id <> destination_account_id),
    CONSTRAINT uq_transfers_id_user UNIQUE (id, user_id),
    CONSTRAINT fk_transfers_source_owner
        FOREIGN KEY (source_account_id, user_id) REFERENCES accounts (id, user_id),
    CONSTRAINT fk_transfers_destination_owner
        FOREIGN KEY (destination_account_id, user_id) REFERENCES accounts (id, user_id)
);

CREATE TABLE transfer_idempotency (
    user_id UUID NOT NULL REFERENCES users (id),
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    transfer_id UUID,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, idempotency_key),
    CONSTRAINT fk_transfer_idempotency_transfer
        FOREIGN KEY (transfer_id, user_id) REFERENCES transfers (id, user_id)
);

CREATE TABLE account_ledger_entries (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    account_id UUID NOT NULL,
    transaction_id UUID,
    transfer_id UUID,
    direction VARCHAR(6) NOT NULL CHECK (direction IN ('CREDIT', 'DEBIT')),
    amount NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    entry_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT ck_ledger_one_source
        CHECK ((transaction_id IS NOT NULL AND transfer_id IS NULL)
            OR (transaction_id IS NULL AND transfer_id IS NOT NULL)),
    CONSTRAINT fk_ledger_account_owner
        FOREIGN KEY (account_id, user_id) REFERENCES accounts (id, user_id),
    CONSTRAINT fk_ledger_transaction_owner
        FOREIGN KEY (transaction_id, user_id) REFERENCES transactions (id, user_id),
    CONSTRAINT fk_ledger_transfer_owner
        FOREIGN KEY (transfer_id, user_id) REFERENCES transfers (id, user_id)
);

CREATE UNIQUE INDEX ux_ledger_transaction ON account_ledger_entries (transaction_id)
    WHERE transaction_id IS NOT NULL;
CREATE UNIQUE INDEX ux_ledger_transfer_account ON account_ledger_entries (transfer_id, account_id)
    WHERE transfer_id IS NOT NULL;
CREATE INDEX idx_ledger_user_account ON account_ledger_entries (user_id, account_id)
    WHERE archived_at IS NULL;

INSERT INTO account_ledger_entries (
    id, user_id, account_id, transaction_id, direction, amount, entry_date, created_at, archived_at
)
SELECT id,
       user_id,
       account_id,
       id,
       CASE transaction_type WHEN 'INCOME' THEN 'CREDIT' ELSE 'DEBIT' END,
       amount,
       transaction_date,
       created_at,
       archived_at
FROM transactions;
