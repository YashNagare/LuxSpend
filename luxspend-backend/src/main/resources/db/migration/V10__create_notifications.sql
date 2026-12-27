CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    type VARCHAR(20) NOT NULL CHECK (
        type IN ('BILL_DUE_SOON', 'BILL_DUE_TODAY', 'CARD_DUE_SOON', 'CARD_DUE_TODAY')
    ),
    title VARCHAR(100) NOT NULL,
    message VARCHAR(500) NOT NULL,
    bill_id UUID,
    card_id UUID,
    due_date DATE NOT NULL,
    deduplication_key VARCHAR(180) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    read_at TIMESTAMPTZ,
    dismissed_at TIMESTAMPTZ,
    CONSTRAINT uq_notifications_user_dedup UNIQUE (user_id, deduplication_key),
    CONSTRAINT ck_notifications_reference CHECK (
        (
            type IN ('BILL_DUE_SOON', 'BILL_DUE_TODAY')
            AND bill_id IS NOT NULL
            AND card_id IS NULL
        )
        OR (
            type IN ('CARD_DUE_SOON', 'CARD_DUE_TODAY')
            AND card_id IS NOT NULL
            AND bill_id IS NULL
        )
    ),
    CONSTRAINT fk_notifications_bill_owner
        FOREIGN KEY (bill_id, user_id) REFERENCES bills (id, user_id),
    CONSTRAINT fk_notifications_card_owner
        FOREIGN KEY (card_id, user_id) REFERENCES cards (id, user_id)
);

CREATE INDEX idx_notifications_user_created_active
    ON notifications (user_id, created_at DESC)
    WHERE dismissed_at IS NULL;

CREATE INDEX idx_notifications_user_unread
    ON notifications (user_id, created_at DESC)
    WHERE read_at IS NULL AND dismissed_at IS NULL;
