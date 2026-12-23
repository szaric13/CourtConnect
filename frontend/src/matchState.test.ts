import { describe, expect, it } from 'vitest';
import { applyMatch, applyScore, isConsistent, lobbyNews, type MatchState } from './matchState';
import type { Match, ScoreUpdate } from './types';

const match: Match = {
  id: 1, court: 'Kalemegdan', dateTime: '2099-01-01T10:00:00Z', playersNeeded: 2, skillLevel: 'BEGINNER',
  status: 'LIVE', creatorUsername: 'ana', participantCount: 2, scoreTeamA: 0, scoreTeamB: 0, revision: 5,
  participants: [
    { username: 'ana', team: 'A', ready: true },
    { username: 'luka', team: 'B', ready: true },
  ],
};
const start: MatchState = { match, events: [] };

function scored(id: number, points: number, scoreTeamA: number, revision: number): ScoreUpdate {
  return {
    type: 'SCORED', scoreTeamA, scoreTeamB: 0, revision,
    event: { id, player: 'ana', team: 'A', points, createdAt: '2099-01-01T10:00:00Z' },
  };
}

describe('match state', () => {
  it('keeps the newest score when updates arrive out of order', () => {
    const state = applyScore(applyScore(start, scored(2, 3, 5, 7)), scored(1, 2, 2, 6));

    expect(state.match.scoreTeamA).toBe(5);
    expect(state.events.map((e) => e.id)).toEqual([1, 2]);
    expect(isConsistent(state)).toBe(true);
  });

  it('ignores an outdated match version', () => {
    expect(applyMatch(start, { ...match, revision: 4, status: 'FULL' })).toBe(start);
  });

  it('removes an undone basket', () => {
    const state = applyScore(applyScore(start, scored(1, 2, 2, 6)), {
      ...scored(1, 2, 0, 7), type: 'UNDONE',
    });

    expect(state.events).toEqual([]);
    expect(state.match.scoreTeamA).toBe(0);
  });

  it('notices a missed message', () => {
    expect(isConsistent(applyScore(start, scored(2, 3, 5, 7)))).toBe(false);
  });

  it('announces players who come and go', () => {
    const luka = match.participants[1]!;
    const after = { ...match, participants: [luka, { username: 'marko', team: null, ready: false }] };

    expect(lobbyNews(match, after)).toEqual(['marko joined the match', 'ana left the match']);
  });
});
