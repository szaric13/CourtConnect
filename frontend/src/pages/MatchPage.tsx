import { useCallback, useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { Link, useParams } from 'react-router';
import { api, errorMessage, isNotFound } from '../api';
import { applyMatch, applyScore, isConsistent, lobbyNews, pointsOf, type MatchState } from '../matchState';
import { useSession, useSubscription } from '../session';
import type { Match, Participant, ScoreEvent, ScoreUpdate, Team } from '../types';
import { capitalize, ErrorNote, formatDate, NotFound, StatusBadge, usePageTitle } from '../ui';
import { Chat } from './Chat';

export function MatchPage() {
  const id = Number(useParams().id);
  // The server closes the connection of a client that asks for updates of an impossible match
  if (!Number.isSafeInteger(id) || id < 1) return <NotFound what="Match" />;
  return <MatchView key={id} id={id} />;
}

function MatchView({ id }: { id: number }) {
  const { session, connection } = useSession();
  const [state, setState] = useState<MatchState | null>(null);
  const latest = useRef<MatchState | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notFound, setNotFound] = useState(false);
  const [news, setNews] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const acting = useRef(false);
  const me = session!.username;

  // The score in the tab helps when the match is open in the background
  usePageTitle(state?.match.status === 'LIVE'
    ? `${state.match.scoreTeamA} : ${state.match.scoreTeamB} ${state.match.court}`
    : state?.match.court);

  const update = useCallback((next: MatchState) => {
    const previous = latest.current;
    latest.current = next;
    setState(next);
    const latestNews = previous && lobbyNews(previous.match, next.match).at(-1);
    if (latestNews) setNews(latestNews);
  }, []);

  const load = useCallback(async () => {
    try {
      const [match, events] = await Promise.all([
        api<Match>('GET', `/matches/${id}`),
        api<ScoreEvent[]>('GET', `/matches/${id}/score/events`),
      ]);
      // Clears a failed first load, but not the reason an action was refused
      if (!latest.current) setError(null);
      // An update may have arrived while loading; keep whichever is newer
      if (!latest.current || match.revision >= latest.current.match.revision) update({ match, events });
    } catch (e) {
      setNotFound(isNotFound(e));
      setError(errorMessage(e));
    }
  }, [id, update]);

  // Runs on open and again after every reconnect, to pick up what was missed
  useEffect(() => {
    void load();
  }, [load, connection]);

  useEffect(() => {
    if (!news) return;
    const timer = setTimeout(() => setNews(null), 4000);
    return () => clearTimeout(timer);
  }, [news]);

  function receiveScore(message: ScoreUpdate) {
    if (!latest.current) return;
    const next = applyScore(latest.current, message);
    update(next);
    if (!isConsistent(next)) void load();
  }

  useSubscription<Match>(`/topic/match/${id}`, (match) => {
    if (latest.current) update(applyMatch(latest.current, match));
  });
  useSubscription<ScoreUpdate>(`/topic/match/${id}/score`, receiveScore);

  // Buttons are not disabled meanwhile, because a disabled button loses keyboard focus
  async function act(method: string, path: string, body?: unknown) {
    if (acting.current) return;
    acting.current = true;
    setBusy(true);
    setError(null);
    try {
      const result = await api<Match | ScoreUpdate>(method, `/matches/${id}${path}`, body);
      if ('event' in result) receiveScore(result);
      else if (latest.current) update(applyMatch(latest.current, result));
    } catch (e) {
      setError(errorMessage(e));
      void load();
    } finally {
      acting.current = false;
      setBusy(false);
    }
  }

  if (notFound) return <NotFound what="Match" />;
  if (!state) return error ? <ErrorNote onRetry={load}>{error}</ErrorNote> : <p className="muted">Loading match…</p>;

  const { match, events } = state;
  const mine = match.participants.find((p) => p.username === me);
  const isCreator = match.creatorUsername === me;
  const inLobby = match.status === 'OPEN' || match.status === 'FULL';
  const undecided = match.participants.filter((p) => !p.team);

  return (
    <>
      <div className="page-head">
        <div>
          <h1>{match.court}</h1>
          <p className="muted">{formatDate(match.dateTime)}, {capitalize(match.skillLevel).toLowerCase()} level</p>
        </div>
        <StatusBadge status={match.status} />
        {!connection && <span className="offline" role="status">Reconnecting…</span>}
      </div>

      <section className="scoreboard" aria-label="Score">
        <span className="side a">Team A</span>
        <output aria-live="polite" data-testid="score">{match.scoreTeamA} : {match.scoreTeamB}</output>
        <span className="side b">Team B</span>
      </section>

      <div className="news" role="status">{news}</div>
      <ErrorNote>{error}</ErrorNote>

      {inLobby && (
        <section className="lobby-actions" aria-label="Your place">
          {!mine && match.status === 'OPEN' && (
            <button className="primary" aria-disabled={busy} onClick={() => act('POST', '/join')}>Join match</button>
          )}
          {!mine && match.status === 'FULL' && <p>This match is full. You can still watch it live.</p>}
          {mine && (
            <>
              <button aria-pressed={mine.team === 'A'} aria-disabled={busy} onClick={() => act('POST', '/team/A')}>Team A</button>
              <button aria-pressed={mine.team === 'B'} aria-disabled={busy} onClick={() => act('POST', '/team/B')}>Team B</button>
              {mine.team && (
                <button className="primary" aria-disabled={busy} onClick={() => act('POST', '/ready')}>
                  {mine.ready ? 'Not ready yet' : "I'm ready"}
                </button>
              )}
              {!isCreator && <button className="link" aria-disabled={busy} onClick={() => act('POST', '/leave')}>Leave match</button>}
            </>
          )}
          <p className="muted">
            {match.participantCount} of {match.playersNeeded} players. The match starts when it is full and everyone is ready.
          </p>
        </section>
      )}

      <div className="teams">
        {(['A', 'B'] as Team[]).map((team) => (
          <TeamList
            key={team}
            team={team}
            players={match.participants.filter((p) => p.team === team)}
            events={events}
            inLobby={inLobby}
            busy={busy}
            onScore={isCreator && match.status === 'LIVE'
              ? (player, points) => act('POST', '/score', { player, points })
              : undefined}
          />
        ))}
      </div>
      {undecided.length > 0 && (
        <p className="muted">Still picking a team: {undecided.map((p) => p.username).join(', ')}</p>
      )}

      {isCreator && match.status !== 'FINISHED' && match.status !== 'CANCELLED' && (
        <section className="creator-actions" aria-label="Match controls">
          {match.status === 'LIVE' && (
            <>
              <button
                aria-disabled={busy}
                disabled={events.length === 0}
                onKeyDown={ignoreHeldKey}
                onClick={() => act('DELETE', '/score/last')}
              >
                Undo last basket
              </button>
              <button
                className="primary"
                aria-disabled={busy}
                onClick={() => confirm('Finish the match and update everyone\'s statistics?') && act('POST', '/finish')}
              >
                Finish match
              </button>
            </>
          )}
          <button className="link" aria-disabled={busy} onClick={() => confirm('Cancel this match for everyone?') && act('POST', '/cancel')}>
            Cancel match
          </button>
        </section>
      )}

      <div className="columns">
        <section className="panel">
          <h2>Play by play</h2>
          {events.length === 0 && <p className="muted">Baskets appear here once the match is live.</p>}
          <ol className="events">
            {events.toReversed().map((event) => (
              <li key={event.id} className={event.team.toLowerCase()}>
                <strong>+{event.points}</strong>
                <span>{event.player}</span>
                <time dateTime={event.createdAt}>
                  {new Date(event.createdAt).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' })}
                </time>
              </li>
            ))}
          </ol>
        </section>
        {mine && <Chat matchId={id} me={me} />}
      </div>
    </>
  );
}

/** Holding Enter down would otherwise add or undo one basket after another. */
function ignoreHeldKey(event: KeyboardEvent) {
  if (event.repeat && event.key === 'Enter') event.preventDefault();
}

interface TeamListProps {
  team: Team;
  players: Participant[];
  events: ScoreEvent[];
  inLobby: boolean;
  busy: boolean;
  /** Left out for people who do not keep the score. */
  onScore?: (player: string, points: number) => void;
}

function TeamList({ team, players, events, inLobby, busy, onScore }: TeamListProps) {
  return (
    <section className={`panel team ${team.toLowerCase()}`} aria-label={`Team ${team}`}>
      <h2>Team {team}</h2>
      {players.length === 0 && <p className="muted">No players yet</p>}
      <ul>
        {players.map((player) => (
          <li key={player.username}>
            <Link to={`/players/${player.username}`}>{player.username}</Link>
            {inLobby && player.ready && <span className="ready">Ready</span>}
            {!inLobby && <strong className="figure">{pointsOf(events, player.username)}</strong>}
            {onScore && (
              <span className="score-buttons" onKeyDown={ignoreHeldKey}>
                {[1, 2, 3].map((points) => (
                  <button
                    key={points}
                    type="button"
                    aria-disabled={busy}
                    aria-label={`${player.username} plus ${points}`}
                    onClick={() => onScore(player.username, points)}
                  >
                    +{points}
                  </button>
                ))}
              </span>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}
