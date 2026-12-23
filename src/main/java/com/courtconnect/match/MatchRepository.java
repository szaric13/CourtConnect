package com.courtconnect.match;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MatchRepository extends JpaRepository<Match, Long> {
    @Query("select count(m) > 0 from Match m join m.participants p where m.id = :matchId and p.user.username = :username")
    boolean isParticipant(Long matchId, String username);
}