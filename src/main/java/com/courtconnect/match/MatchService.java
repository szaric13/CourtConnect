package com.courtconnect.match;

import com.courtconnect.common.PageResponse;
import com.courtconnect.exception.ApiException;
import com.courtconnect.match.dto.*;
import com.courtconnect.realtime.RealtimeMessage;
import com.courtconnect.user.PlayerStatsService;
import com.courtconnect.user.User;
import com.courtconnect.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.function.BiConsumer;

@Service
@RequiredArgsConstructor
public class MatchService {

    /** Catches mistyped years such as 20277. */
    private static final Instant LATEST_DATE = Instant.parse("2100-01-01T00:00:00Z");

    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final ScoreEventRepository scoreEventRepository;
    private final PlayerStatsService playerStatsService;
    private final ApplicationEventPublisher events;

    @Transactional
    public MatchResponse createMatch(MatchCreateRequest request, String username) {
        if (!request.getDateTime().isBefore(LATEST_DATE)) {
            throw ApiException.badRequest("Match date is too far in the future");
        }
        Match match = matchRepository.save(new Match(findUser(username), request.getCourt().strip(),
                request.getDateTime(), request.getPlayersNeeded(), request.getSkillLevel()));
        return MatchMapper.toResponse(match);
    }

    @Transactional(readOnly = true)
    public PageResponse<MatchListResponse> findMatches(MatchFilter filter, int page, int size,
                                                       Sort.Direction order) {
        PageRequest request = PageRequest.of(page, size, Sort.by(order, "dateTime", "id"));
        return PageResponse.of(matchRepository.findAll(filter.toSpecification(), request)
                .map(MatchMapper::toListResponse));
    }

    @Transactional(readOnly = true)
    public MatchResponse getMatch(Long id) {
        return MatchMapper.toResponse(findMatch(id));
    }

    @Transactional
    public MatchResponse joinMatch(Long id, String username) {
        return change(id, username, Match::join);
    }

    @Transactional
    public MatchResponse leaveMatch(Long id, String username) {
        MatchResponse response = apply(id, username, Match::leave);
        events.publishEvent(RealtimeMessage.playerLeft(id, response, username));
        return response;
    }

    @Transactional
    public MatchResponse assignTeam(Long id, Team team, String username) {
        return change(id, username, (match, user) -> match.assignTeam(user, team));
    }

    @Transactional
    public MatchResponse toggleReady(Long id, String username) {
        return change(id, username, Match::toggleReady);
    }

    @Transactional
    public ScoreUpdateResponse addScore(Long id, ScoreUpdateRequest request, String username) {
        Match match = lockMatch(id);
        ScoreEvent event = scoreEventRepository.save(
                match.addScore(findUser(username), request.getPlayer(), request.getPoints()));
        return publishScore(ScoreUpdateResponse.Type.SCORED, match, event);
    }

    @Transactional
    public ScoreUpdateResponse undoLastScore(Long id, String username) {
        Match match = lockMatch(id);
        User user = findUser(username);
        ScoreEvent event = scoreEventRepository.findFirstByMatchIdOrderByIdDesc(id)
                .orElseThrow(() -> ApiException.conflict("There is no basket to undo"));
        match.undoScore(user, event);
        scoreEventRepository.delete(event);
        return publishScore(ScoreUpdateResponse.Type.UNDONE, match, event);
    }

    @Transactional(readOnly = true)
    public List<ScoreEventResponse> getScoreEvents(Long id) {
        findMatch(id);
        return scoreEventRepository.findByMatchIdOrderById(id).stream().map(MatchMapper::toResponse).toList();
    }

    private ScoreUpdateResponse publishScore(ScoreUpdateResponse.Type type, Match match, ScoreEvent event) {
        match.nextRevision();
        ScoreUpdateResponse update = new ScoreUpdateResponse(
                type, MatchMapper.toResponse(event), match.getScoreTeamA(), match.getScoreTeamB(),
                match.getRevision());
        events.publishEvent(RealtimeMessage.score(match.getId(), update));
        return update;
    }

    @Transactional
    public MatchResponse finishMatch(Long id, String username) {
        return change(id, username, (match, user) -> {
            match.finish(user);
            matchRepository.flush();
            playerStatsService.recalculateForMatch(id);
        });
    }

    @Transactional
    public MatchResponse cancelMatch(Long id, String username) {
        return change(id, username, Match::cancel);
    }

    /** Applies a change and sends the new state to everyone watching the match. */
    private MatchResponse change(Long id, String username, BiConsumer<Match, User> action) {
        MatchResponse response = apply(id, username, action);
        events.publishEvent(RealtimeMessage.match(id, response));
        return response;
    }

    private MatchResponse apply(Long id, String username, BiConsumer<Match, User> action) {
        Match match = lockMatch(id);
        action.accept(match, findUser(username));
        match.nextRevision();
        return MatchMapper.toResponse(match);
    }

    /** Every change must start here; see MatchRepository#findByIdForUpdate. */
    private Match lockMatch(Long id) {
        return matchRepository.findByIdForUpdate(id).orElseThrow(() -> ApiException.notFound("Match not found"));
    }

    private Match findMatch(Long id) {
        return matchRepository.findById(id).orElseThrow(() -> ApiException.notFound("Match not found"));
    }

    private User findUser(String username) {
        return userRepository.findByUsername(username).orElseThrow(() -> ApiException.notFound("User not found"));
    }
}
