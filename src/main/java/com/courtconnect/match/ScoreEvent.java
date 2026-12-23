package com.courtconnect.match;

import com.courtconnect.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** One basket. The score of a match is always the sum of its events. */
@Entity
@Table(name = "score_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ScoreEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private User player;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Team team;

    @Column(nullable = false)
    private Integer points;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    ScoreEvent(Match match, User player, Team team, int points) {
        this.match = match;
        this.player = player;
        this.team = team;
        this.points = points;
    }
}
