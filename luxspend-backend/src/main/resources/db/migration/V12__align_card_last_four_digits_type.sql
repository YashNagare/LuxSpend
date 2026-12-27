ALTER TABLE cards
    ALTER COLUMN last_four_digits TYPE VARCHAR(4)
        USING rtrim(last_four_digits)::VARCHAR(4);
