package com.courtconnect.match.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ScoreUpdateRequest {
    @NotBlank
    private String player;  // korisničko ime strelca; tim se zna iz lobija

    @NotNull
    @Min(1)
    @Max(3)
    private Integer points; // 1, 2 ili 3
}
