-- Free text becomes a fixed set of values. Unknown skill levels fall back to INTERMEDIATE,
-- unknown positions to NULL, because the application previously accepted anything.
UPDATE matches SET skill_level = UPPER(TRIM(skill_level));
UPDATE matches SET skill_level = 'INTERMEDIATE'
    WHERE skill_level NOT IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED');
ALTER TABLE matches ADD CONSTRAINT matches_skill_level_check
    CHECK (skill_level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED'));

UPDATE users SET position = UPPER(TRIM(position));
UPDATE users SET position = NULL WHERE position NOT IN ('PG', 'SG', 'SF', 'PF', 'C');
ALTER TABLE users ADD CONSTRAINT users_position_check
    CHECK (position IN ('PG', 'SG', 'SF', 'PF', 'C'));

-- Store absolute time. Existing values are read in the session time zone, which the
-- JDBC driver sets to the zone of the JVM that wrote them.
ALTER TABLE matches ALTER COLUMN date_time TYPE TIMESTAMPTZ(6);
ALTER TABLE chat_messages ALTER COLUMN timestamp TYPE TIMESTAMPTZ(6);
