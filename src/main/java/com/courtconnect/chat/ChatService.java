package com.courtconnect.chat;

import com.courtconnect.chat.dto.ChatMessageRequest;
import com.courtconnect.chat.dto.ChatMessageResponse;
import com.courtconnect.exception.ApiException;
import com.courtconnect.match.MatchRepository;
import com.courtconnect.realtime.RealtimeMessage;
import com.courtconnect.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final UserRepository userRepository;
    private final MatchRepository matchRepository;
    private final ApplicationEventPublisher events;

    @Transactional
    public void sendMessage(ChatMessageRequest request, String username) {
        requireParticipant(request.getMatchId(), username);

        ChatMessage message = new ChatMessage();
        message.setMatch(matchRepository.getReferenceById(request.getMatchId()));
        message.setUser(userRepository.findByUsername(username)
                .orElseThrow(() -> ApiException.notFound("User not found")));
        message.setContent(request.getContent().strip());
        chatMessageRepository.save(message);

        events.publishEvent(RealtimeMessage.chat(request.getMatchId(), toResponse(message)));
    }

    /** The latest messages, oldest first. */
    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getHistory(Long matchId, String username) {
        requireParticipant(matchId, username);
        return chatMessageRepository.findTop100ByMatchIdOrderByIdDesc(matchId).reversed().stream()
                .map(this::toResponse)
                .toList();
    }

    private void requireParticipant(Long matchId, String username) {
        if (!matchRepository.existsById(matchId)) {
            throw ApiException.notFound("Match not found");
        }
        if (!matchRepository.isParticipant(matchId, username)) {
            throw ApiException.forbidden("Only match participants can use the chat");
        }
    }

    private ChatMessageResponse toResponse(ChatMessage message) {
        return ChatMessageResponse.builder()
                .id(message.getId())
                .username(message.getUser().getUsername())
                .content(message.getContent())
                .timestamp(message.getTimestamp())
                .build();
    }
}
