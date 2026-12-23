package com.courtconnect.user;

import com.courtconnect.common.PageResponse;
import com.courtconnect.user.dto.PlayerStatsResponse;
import com.courtconnect.user.dto.RankingResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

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
