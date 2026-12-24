package com.courtconnect.auth.dto;

import com.courtconnect.user.Position;
import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank
    @Pattern(regexp = "[A-Za-z0-9_]{3,30}", message = "must be 3-30 letters, digits or underscores")
    private String username;
    @NotBlank
    @Size(min = 8, max = 72)   // BCrypt uses only the first 72 bytes
    private String password;
    @NotBlank
    @Email
    @Size(max = 255)
    private String email;
    private Position position;

    @Min(100)
    @Max(250)
    private Integer heightCm;
}
