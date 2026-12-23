ALTER TABLE matches DROP CONSTRAINT matches_status_check;
ALTER TABLE matches ADD CONSTRAINT matches_status_check
    CHECK (status IN ('OPEN', 'FULL', 'LIVE', 'FINISHED', 'CANCELLED'));
