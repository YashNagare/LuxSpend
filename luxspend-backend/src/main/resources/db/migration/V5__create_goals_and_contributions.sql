CREATE TABLE goals (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    name VARCHAR(100) NOT NULL,
    target_amount NUMERIC(19, 2) NOT NULL CHECK (target_amount > 0),
    target_date DATE,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR' CHECK (currency = 'INR'),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT uq_goals_id_user UNIQUE (id, user_id)
);

CREATE INDEX idx_goals_user_active_name ON goals (user_id, name)
    WHERE archived_at IS NULL;

CREATE TABLE goal_contributions (
    id UUID PRIMARY KEY,
    goal_id UUID NOT NULL,
    user_id UUID NOT NULL REFERENCES users (id),
    entry_type VARCHAR(12) NOT NULL CHECK (entry_type IN ('CONTRIBUTION', 'WITHDRAWAL')),
    amount NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    contribution_date DATE NOT NULL,
    description VARCHAR(200),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_goal_contributions_id_user UNIQUE (id, user_id),
    CONSTRAINT fk_goal_contributions_goal_owner
        FOREIGN KEY (goal_id, user_id) REFERENCES goals (id, user_id)
);

CREATE INDEX idx_goal_contributions_user_goal_date
    ON goal_contributions (user_id, goal_id, contribution_date, created_at);

CREATE TABLE goal_contribution_idempotency (
    user_id UUID NOT NULL REFERENCES users (id),
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    contribution_id UUID,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, idempotency_key),
    CONSTRAINT fk_goal_contribution_idempotency_event
        FOREIGN KEY (contribution_id, user_id) REFERENCES goal_contributions (id, user_id)
);
