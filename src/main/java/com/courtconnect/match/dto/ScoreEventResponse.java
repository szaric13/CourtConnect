package com.courtconnect.match.dto;

import com.courtconnect.match.Team;

import java.time.Instant;

public record ScoreEventResponse(Long id, String player, Team team, int points, Instant createdAt) {
}
