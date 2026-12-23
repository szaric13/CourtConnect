import type { Match, ScoreEvent, ScoreUpdate } from './types';

export interface MatchState {
  match: Match;
  events: ScoreEvent[];
}

/** Messages can overtake each other, so an older version never replaces a newer one. */
export function applyMatch(state: MatchState, match: Match): MatchState {
  return match.revision < state.match.revision ? state : { ...state, match };
}

export function applyScore(state: MatchState, update: ScoreUpdate): MatchState {
  const others = state.events.filter((event) => event.id !== update.event.id);
  const events =
    update.type === 'SCORED' ? [...others, update.event].sort((a, b) => a.id - b.id) : others;
  if (update.revision <= state.match.revision) return { ...state, events };
  return {
    events,
    match: {
      ...state.match,
      scoreTeamA: update.scoreTeamA,
      scoreTeamB: update.scoreTeamB,
      revision: update.revision,
    },
  };
}

/** False when a message was missed; the page then loads everything again. */
export function isConsistent({ match, events }: MatchState): boolean {
  const total = events.reduce((sum, event) => sum + event.points, 0);
  return total === match.scoreTeamA + match.scoreTeamB;
}

export function pointsOf(events: ScoreEvent[], username: string): number {
  return events.filter((e) => e.player === username).reduce((sum, e) => sum + e.points, 0);
}

/** Describes who came or went between two versions of the lobby. */
export function lobbyNews(before: Match, after: Match): string[] {
  const names = (match: Match) => new Set(match.participants.map((p) => p.username));
  const old = names(before);
  const current = names(after);
  const news = [
    ...[...current].filter((name) => !old.has(name)).map((name) => `${name} joined the match`),
    ...[...old].filter((name) => !current.has(name)).map((name) => `${name} left the match`),
  ];
  if (before.status !== 'LIVE' && after.status === 'LIVE') news.push('Everyone is ready. Game on!');
  if (before.status !== 'CANCELLED' && after.status === 'CANCELLED') news.push('The match was cancelled');
  return news;
}
