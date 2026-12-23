-- Grows with every change, so clients can drop updates that arrive out of order.
ALTER TABLE matches ADD COLUMN revision BIGINT NOT NULL DEFAULT 0;
