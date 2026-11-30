CREATE TABLE transfer_record (
    id SERIAL PRIMARY KEY,
    from_account_id INTEGER NOT NULL REFERENCES account(id),
    to_account_id INTEGER NOT NULL REFERENCES account(id),
    amount NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT transfer_accounts_differ CHECK (from_account_id <> to_account_id)
);
CREATE INDEX transfer_record_created_idx ON transfer_record (created_at DESC, id DESC);
