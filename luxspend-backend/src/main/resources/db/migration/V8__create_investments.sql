CREATE TABLE investments (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    asset_type VARCHAR(24) NOT NULL CHECK (
        asset_type IN (
            'MUTUAL_FUND',
            'STOCK',
            'FIXED_DEPOSIT',
            'GOLD',
            'CRYPTOCURRENCY',
            'RECURRING_DEPOSIT',
            'OTHER'
        )
    ),
    name VARCHAR(150) NOT NULL,
    purchase_date DATE NOT NULL,
    invested_amount NUMERIC(19, 2) NOT NULL CHECK (invested_amount > 0),
    units NUMERIC(19, 6) CHECK (units IS NULL OR units > 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR' CHECK (currency = 'INR'),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    archived_at TIMESTAMPTZ,
    CONSTRAINT uq_investments_id_user UNIQUE (id, user_id)
);

CREATE INDEX idx_investments_user_active_name
    ON investments (user_id, name)
    WHERE archived_at IS NULL;

CREATE TABLE investment_valuations (
    id UUID PRIMARY KEY,
    investment_id UUID NOT NULL,
    user_id UUID NOT NULL REFERENCES users (id),
    valuation_date DATE NOT NULL,
    invested_amount NUMERIC(19, 2) NOT NULL CHECK (invested_amount > 0),
    current_value NUMERIC(19, 2) NOT NULL CHECK (current_value >= 0),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_investment_valuations_id_user UNIQUE (id, user_id),
    CONSTRAINT uq_investment_valuations_position_date UNIQUE (investment_id, valuation_date),
    CONSTRAINT fk_investment_valuations_position_owner
        FOREIGN KEY (investment_id, user_id) REFERENCES investments (id, user_id)
);

CREATE INDEX idx_investment_valuations_position_date
    ON investment_valuations (investment_id, valuation_date DESC);
