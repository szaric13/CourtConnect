import { Link } from 'react-router';
import type { MatchSummary } from './types';
import { capitalize, formatDate, StatusBadge } from './ui';

interface MatchListProps {
  matches: MatchSummary[];
  heading?: 'h2' | 'h3';
}

export function MatchList({ matches, heading: Heading = 'h2' }: MatchListProps) {
  return (
    <ul className="match-list">
      {matches.map((match) => (
        <li key={match.id}>
          <Link to={`/matches/${match.id}`}>
            <StatusBadge status={match.status} />
            <Heading>{match.court}</Heading>
            <p>{formatDate(match.dateTime)}</p>
            <p className="muted">{capitalize(match.skillLevel)}, by {match.creatorUsername}</p>
            <strong className="figure">
              {match.status === 'LIVE' || match.status === 'FINISHED'
                ? `${match.scoreTeamA} : ${match.scoreTeamB}`
                : `${match.participantCount}/${match.playersNeeded}`}
            </strong>
          </Link>
        </li>
      ))}
    </ul>
  );
}
