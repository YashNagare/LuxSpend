CREATE TABLE budgets (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    month_start DATE NOT NULL,
    total_limit NUMERIC(19, 2) NOT NULL CHECK (total_limit > 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR' CHECK (currency = 'INR'),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT ck_budget_month_start CHECK (EXTRACT(DAY FROM month_start) = 1),
    CONSTRAINT uq_budgets_id_user UNIQUE (id, user_id)
);

CREATE UNIQUE INDEX ux_budgets_user_month_active
    ON budgets (user_id, month_start)
    WHERE archived_at IS NULL;

CREATE TABLE budget_category_limits (
    id UUID PRIMARY KEY,
    budget_id UUID NOT NULL,
    user_id UUID NOT NULL REFERENCES users (id),
    category_id UUID NOT NULL,
    amount NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_budget_category_limits_budget_category UNIQUE (budget_id, category_id),
    CONSTRAINT fk_budget_category_limits_budget_owner
        FOREIGN KEY (budget_id, user_id) REFERENCES budgets (id, user_id),
    CONSTRAINT fk_budget_category_limits_category_owner
        FOREIGN KEY (category_id, user_id) REFERENCES categories (id, user_id)
);

CREATE INDEX idx_budget_category_limits_user_budget
    ON budget_category_limits (user_id, budget_id);
