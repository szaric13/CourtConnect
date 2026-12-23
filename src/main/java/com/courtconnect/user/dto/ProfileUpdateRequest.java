package com.courtconnect.user.dto;

import com.courtconnect.user.Position;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Replaces both values; null clears them. */
public record ProfileUpdateRequest(Position position, @Min(100) @Max(250) Integer heightCm) {
}
