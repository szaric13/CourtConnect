package com.courtconnect.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ChatMessageRequest {
    @NotNull
    private Long matchId;

    @NotBlank
    @Size(max = 500)
    private String content;
}
