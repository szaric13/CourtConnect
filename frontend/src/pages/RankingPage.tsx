import { Link, useSearchParams } from 'react-router';
import { useSession } from '../session';
import type { Page, RankingEntry } from '../types';
import { ErrorNote, useApi, usePageTitle } from '../ui';
import { Pager } from './MatchesPage';

export function RankingPage() {
  usePageTitle('Ranking');
  const { session } = useSession();
  const [params, setParams] = useSearchParams();
  const page = Number(params.get('page') ?? 0) || 0;
  const { data, error, reload } = useApi<Page<RankingEntry>>(`/users/ranking?page=${page}`);

  return (
    <>
      <div className="page-head">
        <h1>Ranking</h1>
      </div>
      <p className="muted">Rating is 60% wins and 40% points per game, on a scale from 0 to 10.</p>
      <ErrorNote onRetry={reload}>{error}</ErrorNote>
      {data?.content.length === 0 && <p className="empty">The table starts with the first finished match.</p>}
      {data && data.content.length > 0 && (
        <div className="table-scroll">
          <table>
            <thead>
              <tr><th>#</th><th>Player</th><th>Rating</th><th>Games</th><th>W-D-L</th><th>Points</th></tr>
            </thead>
            <tbody>
              {data.content.map(({ rank, player }) => (
                <tr key={player.username} className={player.username === session?.username ? 'me' : undefined}>
                  <td>{rank}</td>
                  <td><Link to={`/players/${player.username}`}>{player.username}</Link></td>
                  <td><strong>{player.rating.toFixed(1)}</strong></td>
                  <td>{player.gamesPlayed}</td>
                  <td>{player.wins}-{player.draws}-{player.losses}</td>
                  <td>{player.totalPoints}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && <Pager page={data} onChange={(p) => setParams(p ? { page: String(p) } : {})} />}
    </>
  );
}
