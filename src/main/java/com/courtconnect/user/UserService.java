package com.courtconnect.user;

import com.courtconnect.common.PageResponse;
import com.courtconnect.exception.ApiException;
import com.courtconnect.user.dto.PlayerStatsResponse;
import com.courtconnect.user.dto.ProfileUpdateRequest;
import com.courtconnect.user.dto.RankingResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    public PlayerStatsResponse getStats(String username) {
        return toStats(findUser(username));
    }

    @Transactional
    public PlayerStatsResponse updateProfile(String username, ProfileUpdateRequest request) {
        User user = findUser(username);
        user.setPosition(request.position());
        user.setHeightCm(request.heightCm());
        return toStats(user);
    }

    /** Players with at least one finished match, best first. */
    public PageResponse<RankingResponse> getRanking(int page, int size) {
        Page<User> users = userRepository.findRanking(PageRequest.of(page, size));
        int offset = page * size;
        List<RankingResponse> entries = IntStream.range(0, users.getNumberOfElements())
                .mapToObj(i -> new RankingResponse(offset + i + 1, toStats(users.getContent().get(i))))
                .toList();
        return PageResponse.of(new PageImpl<>(entries, users.getPageable(), users.getTotalElements()));
    }

    private User findUser(String username) {
        return userRepository.findByUsername(username).orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private static PlayerStatsResponse toStats(User user) {
        return PlayerStatsResponse.builder()
                .username(user.getUsername())
                .position(user.getPosition())
                .heightCm(user.getHeightCm())
                .rating(user.getRating())
                .gamesPlayed(user.getGamesPlayed())
                .wins(user.getWins())
                .draws(user.getDraws())
                .losses(user.getLosses())
                .totalPoints(user.getTotalPoints())
                .build();
    }
}
