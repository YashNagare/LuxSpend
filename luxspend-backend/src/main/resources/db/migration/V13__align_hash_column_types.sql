ALTER TABLE refresh_tokens
    ALTER COLUMN token_hash TYPE VARCHAR(64)
        USING rtrim(token_hash)::VARCHAR(64);

ALTER TABLE transfer_idempotency
    ALTER COLUMN request_hash TYPE VARCHAR(64)
        USING rtrim(request_hash)::VARCHAR(64);

ALTER TABLE goal_contribution_idempotency
    ALTER COLUMN request_hash TYPE VARCHAR(64)
        USING rtrim(request_hash)::VARCHAR(64);
