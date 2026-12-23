package com.courtconnect.user;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PlayerStatsService {

    private final JdbcTemplate jdbc;

    /**
     * Recomputes the statistics of everyone who played, from all their finished matches.
     * The match must already be flushed to the database as FINISHED.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recalculateForMatch(Long matchId) {
        // Players may finish two matches at once. Locking first, in a fixed order, makes the
        // second transaction wait and then see the result of the first, without deadlocks.
        jdbc.queryForList("""
                SELECT id FROM users
                WHERE id IN (SELECT user_id FROM match_participants WHERE match_id = ?)
                ORDER BY id FOR NO KEY UPDATE
                """, matchId);
        jdbc.update("""
                UPDATE users u
                SET games_played = s.games_played, wins = s.wins, draws = s.draws, losses = s.losses,
                    total_points = s.total_points, rating = s.rating
                FROM player_stats s
                WHERE s.user_id = u.id
                  AND u.id IN (SELECT user_id FROM match_participants WHERE match_id = ?)
                """, matchId);
    }
}
