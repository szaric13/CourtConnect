package com.courtconnect.match.dto;

import com.courtconnect.match.SkillLevel;
import com.courtconnect.match.MatchStatus;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class MatchResponse {
    private Long id;
    private String court;
    private Instant dateTime;
    private Integer playersNeeded;
    private SkillLevel skillLevel;
    private MatchStatus status;
    private String creatorUsername;
    private Integer participantCount;
    private List<ParticipantResponse> participants;
    private Integer scoreTeamA;
    private Integer scoreTeamB;
    private long revision;
}
