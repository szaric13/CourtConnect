package com.courtconnect.match;

import com.courtconnect.match.dto.MatchListResponse;
import com.courtconnect.match.dto.MatchResponse;
import com.courtconnect.match.dto.ParticipantResponse;
import com.courtconnect.match.dto.ScoreEventResponse;

final class MatchMapper {

    private MatchMapper() {
    }

    static MatchResponse toResponse(Match match) {
        return MatchResponse.builder()
                .id(match.getId())
                .court(match.getCourt())
                .dateTime(match.getDateTime())
                .playersNeeded(match.getPlayersNeeded())
                .skillLevel(match.getSkillLevel())
                .status(match.getStatus())
                .creatorUsername(match.getCreator().getUsername())
                .participantCount(match.getParticipants().size())
                .participants(match.getParticipants().stream()
                        .map(p -> new ParticipantResponse(p.getUser().getUsername(), p.getTeam(), p.isReady()))
                        .toList())
                .scoreTeamA(match.getScoreTeamA())
                .scoreTeamB(match.getScoreTeamB())
                .revision(match.getRevision())
                .build();
    }

    static ScoreEventResponse toResponse(ScoreEvent event) {
        return new ScoreEventResponse(event.getId(), event.getPlayer().getUsername(),
                event.getTeam(), event.getPoints(), event.getCreatedAt());
    }

    static MatchListResponse toListResponse(Match match) {
        return MatchListResponse.builder()
                .id(match.getId())
                .court(match.getCourt())
                .dateTime(match.getDateTime())
                .playersNeeded(match.getPlayersNeeded())
                .skillLevel(match.getSkillLevel())
                .status(match.getStatus())
                .creatorUsername(match.getCreator().getUsername())
                .participantCount(match.getParticipants().size())
                .scoreTeamA(match.getScoreTeamA())
                .scoreTeamB(match.getScoreTeamB())
                .build();
    }
}
