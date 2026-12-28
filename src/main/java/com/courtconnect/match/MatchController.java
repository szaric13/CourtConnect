package com.courtconnect.match;

import com.courtconnect.common.PageResponse;
import com.courtconnect.match.dto.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/matches")
@RequiredArgsConstructor
public class MatchController {

    private final MatchService matchService;

    @PostMapping
    public ResponseEntity<MatchResponse> createMatch(@Valid @RequestBody MatchCreateRequest request,
                                                     Authentication authentication) {
        String username = authentication.getName();
        return ResponseEntity.status(HttpStatus.CREATED).body(matchService.createMatch(request, username));
    }

    @GetMapping
    public PageResponse<MatchListResponse> findMatches(
            @RequestParam(required = false) Set<MatchStatus> status,
            @RequestParam(required = false) SkillLevel skillLevel,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String court,
            @RequestParam(required = false) String player,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "ASC") Sort.Direction order) {
        return matchService.findMatches(new MatchFilter(status, skillLevel, from, to, court, player),
                page, size, order);
    }

    @GetMapping("/{id}")
    public ResponseEntity<MatchResponse> getMatch(@PathVariable Long id) {
        return ResponseEntity.ok(matchService.getMatch(id));
    }

    @PostMapping("/{id}/join")
    public ResponseEntity<MatchResponse> joinMatch(@PathVariable Long id,
                                                   Authentication authentication) {
        String username = authentication.getName();
        return ResponseEntity.ok(matchService.joinMatch(id, username));
    }

    @PostMapping("/{id}/leave")
    public ResponseEntity<MatchResponse> leaveMatch(@PathVariable Long id,
                                                    Authentication authentication) {
        String username = authentication.getName();
        return ResponseEntity.ok(matchService.leaveMatch(id, username));
    }

    @PostMapping("/{id}/team/{team}")
    public ResponseEntity<MatchResponse> assignTeam(@PathVariable Long id,
                                                    @PathVariable Team team,
                                                    Authentication authentication) {
        return ResponseEntity.ok(matchService.assignTeam(id, team, authentication.getName()));
    }

    @PostMapping("/{id}/ready")
    public ResponseEntity<MatchResponse> toggleReady(@PathVariable Long id,
                                                     Authentication authentication) {
        return ResponseEntity.ok(matchService.toggleReady(id, authentication.getName()));
    }

    @PostMapping("/{id}/score")
    public ResponseEntity<ScoreUpdateResponse> updateScore(@PathVariable Long id,
                                                           @Valid @RequestBody ScoreUpdateRequest request,
                                                           Authentication authentication) {
        return ResponseEntity.ok(matchService.addScore(id, request, authentication.getName()));
    }

    @DeleteMapping("/{id}/score/last")
    public ResponseEntity<ScoreUpdateResponse> undoLastScore(@PathVariable Long id,
                                                             Authentication authentication) {
        return ResponseEntity.ok(matchService.undoLastScore(id, authentication.getName()));
    }

    @GetMapping("/{id}/score/events")
    public ResponseEntity<List<ScoreEventResponse>> getScoreEvents(@PathVariable Long id) {
        return ResponseEntity.ok(matchService.getScoreEvents(id));
    }

    @PostMapping("/{id}/finish")
    public ResponseEntity<MatchResponse> finishMatch(@PathVariable Long id,
                                                     Authentication authentication) {
        return ResponseEntity.ok(matchService.finishMatch(id, authentication.getName()));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<MatchResponse> cancelMatch(@PathVariable Long id,
                                                     Authentication authentication) {
        return ResponseEntity.ok(matchService.cancelMatch(id, authentication.getName()));
    }
}
