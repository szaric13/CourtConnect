package com.courtconnect.match;

import com.courtconnect.exception.ApiException;
import com.courtconnect.match.dto.*;
import com.courtconnect.user.User;
import com.courtconnect.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.BiConsumer;

@Service
@RequiredArgsConstructor
public class MatchService {

    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final ScoreEventRepository scoreEventRepository;
    private final SimpMessagingTemplate messagingTemplate;

    @Transactional
    public MatchResponse createMatch(MatchCreateRequest request, String username) {
        Match match = matchRepository.save(new Match(findUser(username), request.getCourt().strip(),
                request.getDateTime(), request.getPlayersNeeded(), request.getSkillLevel()));
        return MatchMapper.toResponse(match);
    }

    @Transactional(readOnly = true)
    public List<MatchListResponse> getAllMatches() {
        return matchRepository.findAll().stream().map(MatchMapper::toListResponse).toList();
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
        return change(id, username, Match::leave);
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
        ScoreUpdateResponse update = new ScoreUpdateResponse(
                type, MatchMapper.toResponse(event), match.getScoreTeamA(), match.getScoreTeamB());
        messagingTemplate.convertAndSend("/topic/match/" + match.getId() + "/score", update);
        return update;
    }

    @Transactional
    public MatchResponse finishMatch(Long id, String username) {
        return change(id, username, (match, user) -> {
            match.finish(user);
            updateStats(match);
        });
    }

    @Transactional
    public MatchResponse cancelMatch(Long id, String username) {
        return change(id, username, Match::cancel);
    }

    /** Applies a change and sends the new state to everyone watching the match. */
    private MatchResponse change(Long id, String username, BiConsumer<Match, User> action) {
        Match match = lockMatch(id);
        action.accept(match, findUser(username));
        MatchResponse response = MatchMapper.toResponse(match);
        messagingTemplate.convertAndSend("/topic/match/" + id, response);
        return response;
    }

    private void updateStats(Match match) {
        int difference = match.getScoreTeamA() - match.getScoreTeamB();
        for (MatchParticipant participant : match.getParticipants()) {
            User user = participant.getUser();
            boolean teamA = participant.getTeam() == Team.A;
            user.setGamesPlayed(user.getGamesPlayed() + 1);
            user.setTotalPoints(user.getTotalPoints() + (teamA ? match.getScoreTeamA() : match.getScoreTeamB()));
            if (difference != 0) {
                if (teamA == difference > 0) {
                    user.setWins(user.getWins() + 1);
                } else {
                    user.setLosses(user.getLosses() + 1);
                }
            }
        }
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
