package com.courtconnect.match.dto;

import com.courtconnect.match.Team;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class ScoreUpdateRequest {
    @NotNull
    private Team team;

    @NotNull
    @Min(1)
    @Max(3)
    private Integer points; // 1, 2 ili 3
}