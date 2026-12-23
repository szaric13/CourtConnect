package com.courtconnect.match;

import com.courtconnect.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A player's place in one match. A player without a team has joined but not picked a side yet. */
@Entity
@Table(name = "match_participants")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MatchParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    private Team team;

    @Setter(AccessLevel.PACKAGE)
    @Column(nullable = false)
    private boolean ready;

    MatchParticipant(Match match, User user) {
        this.match = match;
        this.user = user;
    }

    /** Changing sides withdraws an earlier "ready". */
    void setTeam(Team team) {
        if (this.team != team) {
            this.team = team;
            this.ready = false;
        }
    }
}
