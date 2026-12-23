package com.courtconnect.match;

import com.courtconnect.exception.ApiException;
import com.courtconnect.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Owns the rules of a match: who can join, when it starts and how its score changes. */
@Entity
@Table(name = "matches")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String court;

    @Column(nullable = false)
    private Instant dateTime;

    @Column(nullable = false)
    private Integer playersNeeded;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SkillLevel skillLevel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MatchStatus status = MatchStatus.OPEN;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id", nullable = false)
    private User creator;

    @OneToMany(mappedBy = "match", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<MatchParticipant> participants = new ArrayList<>();

    @Column(nullable = false)
    private Integer scoreTeamA = 0;

    @Column(nullable = false)
    private Integer scoreTeamB = 0;

    /** Grows with every change, so clients can drop updates that arrive out of order. */
    @Column(nullable = false)
    private long revision;

    /** The creator joins automatically. */
    public Match(User creator, String court, Instant dateTime, int playersNeeded, SkillLevel skillLevel) {
        this.creator = creator;
        this.court = court;
        this.dateTime = dateTime;
        this.playersNeeded = playersNeeded;
        this.skillLevel = skillLevel;
        participants.add(new MatchParticipant(this, creator));
    }

    public void join(User user) {
        if (status != MatchStatus.OPEN) {
            throw ApiException.conflict("Match is not open for joining");
        }
        if (isParticipant(user)) {
            throw ApiException.conflict("User already in match");
        }
        participants.add(new MatchParticipant(this, user));
        if (participants.size() >= playersNeeded) {
            status = MatchStatus.FULL;
        }
    }

    public void leave(User user) {
        requireNotStarted();
        MatchParticipant participant = participant(user);
        if (isCreator(user)) {
            throw ApiException.conflict("Creator cannot leave the match, cancel it instead");
        }
        participants.remove(participant);
        if (participants.size() < playersNeeded) {
            status = MatchStatus.OPEN;
        }
    }

    public void assignTeam(User user, Team team) {
        requireNotStarted();
        MatchParticipant participant = participant(user);
        long others = participants.stream().filter(p -> p != participant && p.getTeam() == team).count();
        if (others >= maxTeamSize()) {
            throw ApiException.conflict("Team " + team + " is full");
        }
        participant.setTeam(team);
    }

    /** The match goes live once it is full and every player has a team and is ready. */
    public void toggleReady(User user) {
        requireNotStarted();
        MatchParticipant participant = participant(user);
        if (participant.getTeam() == null) {
            throw ApiException.conflict("Pick a team first");
        }
        participant.setReady(!participant.isReady());

        if (status == MatchStatus.FULL && participants.stream().allMatch(MatchParticipant::isReady)) {
            status = MatchStatus.LIVE;
        }
    }

    /** The creator keeps the score, so two players cannot enter the same basket. */
    public ScoreEvent addScore(User scorekeeper, String player, int points) {
        requireCreator(scorekeeper);
        requireLive();
        MatchParticipant scorer = participants.stream()
                .filter(p -> p.getUser().getUsername().equals(player))
                .findFirst()
                .orElseThrow(() -> ApiException.badRequest("Player is not in this match"));
        changeScore(scorer.getTeam(), points);
        return new ScoreEvent(this, scorer.getUser(), scorer.getTeam(), points);
    }

    public void undoScore(User scorekeeper, ScoreEvent event) {
        requireCreator(scorekeeper);
        requireLive();
        changeScore(event.getTeam(), -event.getPoints());
    }

    private void changeScore(Team team, int points) {
        if (team == Team.A) {
            scoreTeamA += points;
        } else {
            scoreTeamB += points;
        }
    }

    public void finish(User user) {
        requireCreator(user);
        requireLive();
        status = MatchStatus.FINISHED;
    }

    public void cancel(User user) {
        requireCreator(user);
        if (status == MatchStatus.FINISHED || status == MatchStatus.CANCELLED) {
            throw ApiException.conflict("Match has already ended");
        }
        status = MatchStatus.CANCELLED;
    }

    void nextRevision() {
        revision++;
    }

    public boolean isParticipant(User user) {
        return participants.stream().anyMatch(p -> p.getUser().getId().equals(user.getId()));
    }

    private MatchParticipant participant(User user) {
        return participants.stream()
                .filter(p -> p.getUser().getId().equals(user.getId()))
                .findFirst()
                .orElseThrow(() -> ApiException.forbidden("User not in match"));
    }

    private boolean isCreator(User user) {
        return creator.getId().equals(user.getId());
    }

    /** With an odd number of players one team has one more. */
    private int maxTeamSize() {
        return (playersNeeded + 1) / 2;
    }

    private void requireCreator(User user) {
        if (!isCreator(user)) {
            throw ApiException.forbidden("Only the match creator can do this");
        }
    }

    private void requireNotStarted() {
        if (status != MatchStatus.OPEN && status != MatchStatus.FULL) {
            throw ApiException.conflict("Match already started");
        }
    }

    private void requireLive() {
        if (status != MatchStatus.LIVE) {
            throw ApiException.conflict("Match is not live");
        }
    }
}
