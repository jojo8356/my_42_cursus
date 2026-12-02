ALTER TABLE pool ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE pool ADD COLUMN booked INTEGER NOT NULL DEFAULT 0;
CREATE UNIQUE INDEX uq_pool_active_name_city
    ON pool (LOWER(name), LOWER(city)) WHERE deleted_at IS NULL;
