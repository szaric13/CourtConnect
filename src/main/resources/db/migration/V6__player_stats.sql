-- Statistics derived from finished matches and recorded baskets.
-- rating (0-10): 60% win rate, 40% points per game (20 or more counts as full marks).
-- The win rate starts from five imaginary matches at 50%, so one lucky win does not top the table.
CREATE VIEW player_stats AS
SELECT r.user_id,
       COUNT(*)                                       AS games_played,
       COUNT(*) FILTER (WHERE r.own > r.opponent)     AS wins,
       COUNT(*) FILTER (WHERE r.own = r.opponent)     AS draws,
       COUNT(*) FILTER (WHERE r.own < r.opponent)     AS losses,
       SUM(r.points)                                  AS total_points,
       ROUND(6.0 * (COUNT(*) FILTER (WHERE r.own > r.opponent)
                    + 0.5 * COUNT(*) FILTER (WHERE r.own = r.opponent) + 2.5) / (COUNT(*) + 5)
             + 4.0 * LEAST(SUM(r.points)::numeric / COUNT(*) / 20, 1), 1) AS rating
FROM (SELECT p.user_id,
             CASE p.team WHEN 'A' THEN m.score_teama ELSE m.score_teamb END AS own,
             CASE p.team WHEN 'A' THEN m.score_teamb ELSE m.score_teama END AS opponent,
             COALESCE((SELECT SUM(e.points) FROM score_events e
                       WHERE e.match_id = m.id AND e.player_id = p.user_id), 0) AS points
      FROM match_participants p
               JOIN matches m ON m.id = p.match_id
      WHERE m.status = 'FINISHED' AND p.team IS NOT NULL) r
GROUP BY r.user_id;

-- Copied to users when a match finishes, so the ranking does not aggregate everything on each read.
-- Old point totals counted the whole team's score for every player and cannot be recovered.
UPDATE users SET games_played = 0, wins = 0, losses = 0, total_points = 0, rating = 0;
ALTER TABLE users
    ADD COLUMN draws INTEGER NOT NULL DEFAULT 0,
    ALTER COLUMN games_played SET DEFAULT 0, ALTER COLUMN games_played SET NOT NULL,
    ALTER COLUMN wins SET DEFAULT 0,         ALTER COLUMN wins SET NOT NULL,
    ALTER COLUMN losses SET DEFAULT 0,       ALTER COLUMN losses SET NOT NULL,
    ALTER COLUMN total_points SET DEFAULT 0, ALTER COLUMN total_points SET NOT NULL,
    ALTER COLUMN rating SET DEFAULT 0,       ALTER COLUMN rating SET NOT NULL;

UPDATE users u
SET games_played = s.games_played, wins = s.wins, draws = s.draws, losses = s.losses,
    total_points = s.total_points, rating = s.rating
FROM player_stats s
WHERE s.user_id = u.id;

CREATE INDEX users_ranking_idx ON users (rating DESC, wins DESC, total_points DESC, id) WHERE games_played > 0;
