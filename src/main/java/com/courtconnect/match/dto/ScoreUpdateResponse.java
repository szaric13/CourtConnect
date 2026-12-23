package com.courtconnect.match.dto;

/** Sent to everyone watching when a basket is added or undone. Scores are totals after the change. */
public record ScoreUpdateResponse(Type type, ScoreEventResponse event, int scoreTeamA, int scoreTeamB,
                                  long revision) {

    public enum Type { SCORED, UNDONE }
}
