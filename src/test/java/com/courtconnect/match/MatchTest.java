package com.courtconnect.match;

import com.courtconnect.exception.ApiException;
import com.courtconnect.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MatchTest {

    private final User ana = user(1);
    private final User luka = user(2);
    private final User marko = user(3);
    private Match match;

    @BeforeEach
    void createMatchForTwo() {
        match = new Match(ana, "Kalemegdan", Instant.now(), 2, SkillLevel.INTERMEDIATE);
    }

    @Test
    void creatorJoinsAutomatically() {
        assertThat(match.isParticipant(ana)).isTrue();
        assertThat(match.getStatus()).isEqualTo(MatchStatus.OPEN);
    }

    @Test
    void becomesFullAndReopensWhenPlayerLeaves() {
        match.join(luka);
        assertThat(match.getStatus()).isEqualTo(MatchStatus.FULL);
        assertRejected(() -> match.join(marko), "not open");

        match.leave(luka);
        assertThat(match.getStatus()).isEqualTo(MatchStatus.OPEN);
        assertThat(match.isParticipant(luka)).isFalse();
    }

    @Test
    void playerCannotJoinTwice() {
        assertRejected(() -> match.join(ana), "already in match");
    }

    @Test
    void outsiderCannotPickTeam() {
        assertRejected(() -> match.assignTeam(marko, Team.A), "not in match");
    }

    @Test
    void readyNeedsTeam() {
        assertRejected(() -> match.toggleReady(ana), "team");
    }

    @Test
    void changingTeamWithdrawsReady() {
        match.assignTeam(ana, Team.A);
        match.toggleReady(ana);
        match.assignTeam(ana, Team.B);

        assertThat(match.getParticipants().getFirst().isReady()).isFalse();
    }

    @Test
    void startsOnlyWhenFullAndEveryoneIsReady() {
        match.assignTeam(ana, Team.A);
        match.toggleReady(ana);
        assertThat(match.getStatus()).isEqualTo(MatchStatus.OPEN);

        match.join(luka);
        match.assignTeam(luka, Team.B);
        assertThat(match.getStatus()).isEqualTo(MatchStatus.FULL);

        match.toggleReady(luka);
        assertThat(match.getStatus()).isEqualTo(MatchStatus.LIVE);
        assertRejected(() -> match.leave(luka), "already started");
    }

    private static void assertRejected(Runnable action, String message) {
        assertThatThrownBy(action::run).isInstanceOf(ApiException.class).hasMessageContaining(message);
    }

    private static User user(long id) {
        User user = new User();
        user.setId(id);
        user.setUsername("user" + id);
        return user;
    }
}
