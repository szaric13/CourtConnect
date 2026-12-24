package com.courtconnect.user.dto;

import com.courtconnect.user.Position;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PlayerStatsResponse {
    private String username;
    private Position position;
    private Integer heightCm;
    private Double rating;
    private Integer gamesPlayed;
    private Integer wins;
    private Integer draws;
    private Integer losses;
    private Integer totalPoints;
}
