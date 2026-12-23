package com.courtconnect.chat;

import com.courtconnect.chat.dto.ChatMessageRequest;
import com.courtconnect.chat.dto.ChatMessageResponse;
import com.courtconnect.exception.ApiException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @MessageMapping("/chat.sendMessage")
    public void sendMessage(@Valid @Payload ChatMessageRequest request, Principal principal) {
        chatService.sendMessage(request, principal.getName());
    }

    @GetMapping("/api/matches/{matchId}/chat/history")
    public List<ChatMessageResponse> getChatHistory(@PathVariable Long matchId, Authentication authentication) {
        return chatService.getHistory(matchId, authentication.getName());
    }

    @MessageExceptionHandler(ApiException.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public Map<String, String> handleApiException(ApiException ex) {
        return Map.of("message", ex.getMessage());
    }

    @MessageExceptionHandler(MethodArgumentNotValidException.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public Map<String, String> handleInvalidMessage() {
        return Map.of("message", "Message must have 1 to 500 characters");
    }
}
