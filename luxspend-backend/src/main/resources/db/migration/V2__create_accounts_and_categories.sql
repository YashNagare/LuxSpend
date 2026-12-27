CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    name VARCHAR(100) NOT NULL,
    account_type VARCHAR(16) NOT NULL CHECK (account_type IN ('BANK', 'CASH', 'OTHER')),
    institution VARCHAR(100),
    opening_balance NUMERIC(19, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR' CHECK (currency = 'INR'),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT ck_cash_opening_balance_nonnegative
        CHECK (account_type <> 'CASH' OR opening_balance >= 0)
);

CREATE INDEX idx_accounts_user_active_name ON accounts (user_id, name) WHERE archived_at IS NULL;

CREATE TABLE categories (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    parent_id UUID,
    name VARCHAR(100) NOT NULL,
    category_type VARCHAR(8) NOT NULL CHECK (category_type IN ('INCOME', 'EXPENSE')),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT fk_categories_parent_owner
        FOREIGN KEY (parent_id, user_id) REFERENCES categories (id, user_id),
    CONSTRAINT uq_categories_id_user UNIQUE (id, user_id)
);

CREATE UNIQUE INDEX ux_categories_root_name
    ON categories (user_id, category_type, LOWER(name))
    WHERE parent_id IS NULL;
CREATE UNIQUE INDEX ux_categories_child_name
    ON categories (user_id, parent_id, category_type, LOWER(name))
    WHERE parent_id IS NOT NULL;
CREATE INDEX idx_categories_user_parent ON categories (user_id, parent_id);
