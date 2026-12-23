package com.courtconnect.match;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ScoreEventRepository extends JpaRepository<ScoreEvent, Long> {

    @EntityGraph(attributePaths = "player")
    List<ScoreEvent> findByMatchIdOrderById(Long matchId);

    Optional<ScoreEvent> findFirstByMatchIdOrderByIdDesc(Long matchId);
}
