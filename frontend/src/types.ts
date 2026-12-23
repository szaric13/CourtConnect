export type Team = 'A' | 'B';
export type MatchStatus = 'OPEN' | 'FULL' | 'LIVE' | 'FINISHED' | 'CANCELLED';
export type SkillLevel = 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
export type Position = 'PG' | 'SG' | 'SF' | 'PF' | 'C';

export interface MatchSummary {
  id: number;
  court: string;
  dateTime: string;
  playersNeeded: number;
  skillLevel: SkillLevel;
  status: MatchStatus;
  creatorUsername: string;
  participantCount: number;
  scoreTeamA: number;
  scoreTeamB: number;
}

export interface Participant {
  username: string;
  team: Team | null;
  ready: boolean;
}

export interface Match extends MatchSummary {
  participants: Participant[];
  revision: number;
}

export interface ScoreEvent {
  id: number;
  player: string;
  team: Team;
  points: number;
  createdAt: string;
}

export interface ScoreUpdate {
  type: 'SCORED' | 'UNDONE';
  event: ScoreEvent;
  scoreTeamA: number;
  scoreTeamB: number;
  revision: number;
}

export interface ChatMessage {
  id: number;
  username: string;
  content: string;
  timestamp: string;
}

export interface PlayerStats {
  username: string;
  position: Position | null;
  heightCm: number | null;
  rating: number;
  gamesPlayed: number;
  wins: number;
  draws: number;
  losses: number;
  totalPoints: number;
}

export interface RankingEntry {
  rank: number;
  player: PlayerStats;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Session {
  token: string;
  username: string;
}
