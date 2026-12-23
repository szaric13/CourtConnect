package com.courtconnect.match.dto;

import com.courtconnect.match.Team;

/** team is null until the player picks a side. */
public record ParticipantResponse(String username, Team team, boolean ready) {
}
