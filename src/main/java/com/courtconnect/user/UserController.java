package com.courtconnect.user;

import com.courtconnect.common.PageResponse;
import com.courtconnect.realtime.OnlineUsers;
import com.courtconnect.user.dto.PlayerStatsResponse;
import com.courtconnect.user.dto.ProfileUpdateRequest;
import com.courtconnect.user.dto.RankingResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final OnlineUsers onlineUsers;

    /** Usernames of everyone with an open WebSocket connection. */
    @GetMapping("/online")
    public Set<String> getOnlineUsers() {
        return onlineUsers.usernames();
    }

    @GetMapping("/me")
    public PlayerStatsResponse getMyProfile(Authentication authentication) {
        return userService.getStats(authentication.getName());
    }

    @PutMapping("/me")
    public PlayerStatsResponse updateMyProfile(@Valid @RequestBody ProfileUpdateRequest request,
                                               Authentication authentication) {
        return userService.updateProfile(authentication.getName(), request);
    }

    @GetMapping("/{username}/stats")
    public PlayerStatsResponse getPlayerStats(@PathVariable String username) {
        return userService.getStats(username);
    }

    @GetMapping("/ranking")
    public PageResponse<RankingResponse> getRanking(
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return userService.getRanking(page, size);
    }
}
