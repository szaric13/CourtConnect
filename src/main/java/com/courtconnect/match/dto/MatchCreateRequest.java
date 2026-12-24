package com.courtconnect.match.dto;

import com.courtconnect.match.SkillLevel;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.time.Instant;

@Data
public class MatchCreateRequest {
    @NotBlank
    @Size(max = 100)
    private String court;

    @NotNull
    @Future
    private Instant dateTime;

    @NotNull
    @Min(2)
    @Max(20)
    private Integer playersNeeded;

    @NotNull
    private SkillLevel skillLevel;
}
