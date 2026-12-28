import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import type { MatchSummary, Page } from '../types';
import { capitalize, ErrorNote, formatDate, StatusBadge, useApi } from '../ui';

const VIEWS = {
  upcoming: { label: 'Upcoming', query: 'status=OPEN,FULL' },
  live: { label: 'Live now', query: 'status=LIVE' },
  finished: { label: 'Finished', query: 'status=FINISHED&order=DESC' },
};
type View = keyof typeof VIEWS;

export function MatchesPage() {
  const [params, setParams] = useSearchParams();
  const requested = params.get('view') as View;
  const view: View = requested in VIEWS ? requested : 'upcoming';
  const level = params.get('level') ?? '';
  const court = params.get('court') ?? '';
  const page = Number(params.get('page') ?? 0) || 0;
  // Leaves out matches that never started, but keeps those running a little late
  const [from] = useState(() => new Date(Date.now() - 3 * 3_600_000).toISOString());

  const { data, error } = useApi<Page<MatchSummary>>(
    `/matches?${VIEWS[view].query}&size=12&page=${page}`
      + (level && `&skillLevel=${level}`) + (court && `&court=${encodeURIComponent(court)}`) + (view === 'upcoming' ? `&from=${from}` : ''),
  );
  const { data: online } = useApi<string[]>('/users/online');

  function change(next: Record<string, string>, options?: { replace: boolean }) {
    const all = { view, level, court, ...next };
    setParams(Object.fromEntries(Object.entries(all).filter(([, value]) => value)), options);
  }

  return (
    <>
      <div className="page-head">
        <h1>Matches</h1>
        {online && online.length > 0 && <span className="online">{online.length} online</span>}
        <Link to="/matches/new" className="button primary">Create match</Link>
      </div>

      <div className="filters">
        <div className="tabs" role="group" aria-label="Show">
          {(Object.keys(VIEWS) as View[]).map((key) => (
            <button key={key} type="button" aria-pressed={key === view} onClick={() => change({ view: key, page: '' })}>
              {VIEWS[key].label}
            </button>
          ))}
        </div>
        <CourtSearch value={court} onSearch={(text) => change({ court: text, page: '' }, { replace: true })} />
        <select aria-label="Skill level" value={level} onChange={(e) => change({ level: e.target.value, page: '' })}>
          <option value="">Any level</option>
          <option value="BEGINNER">Beginner</option>
          <option value="INTERMEDIATE">Intermediate</option>
          <option value="ADVANCED">Advanced</option>
        </select>
      </div>

      <ErrorNote>{error}</ErrorNote>
      {data?.content.length === 0 && court && <p className="empty">No matches at “{court}”.</p>}
      {data?.content.length === 0 && !court && (
        <p className="empty">No matches here yet. <Link to="/matches/new">Create one</Link> and invite your crew.</p>
      )}
      <ul className="match-list">
        {data?.content.map((match) => (
          <li key={match.id}>
            <Link to={`/matches/${match.id}`}>
              <StatusBadge status={match.status} />
              <h2>{match.court}</h2>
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
      {data && <Pager page={data} onChange={(p) => change({ page: String(p) })} />}
    </>
  );
}

/** Searches shortly after typing stops, so not every letter sends a request. */
function CourtSearch({ value, onSearch }: { value: string; onSearch: (text: string) => void }) {
  const [text, setText] = useState(value);
  const search = useRef(onSearch);
  useEffect(() => {
    search.current = onSearch;
  });

  useEffect(() => {
    if (text.trim() === value) return;
    const timer = setTimeout(() => search.current(text.trim()), 300);
    return () => clearTimeout(timer);
  }, [text, value]);

  // Follows the address bar, for example after going back
  useEffect(() => {
    setText((current) => (current.trim() === value ? current : value));
  }, [value]);

  return (
    <input
      type="search"
      aria-label="Search by court"
      placeholder="Search by court"
      maxLength={100}
      value={text}
      onChange={(event) => setText(event.target.value)}
    />
  );
}

export function Pager({ page, onChange }: { page: Page<unknown>; onChange: (page: number) => void }) {
  if (page.totalPages <= 1) return null;
  return (
    <nav className="pager" aria-label="Pages">
      <button type="button" disabled={page.page === 0} onClick={() => onChange(page.page - 1)}>Previous</button>
      <span>Page {page.page + 1} of {page.totalPages}</span>
      <button type="button" disabled={page.page + 1 >= page.totalPages} onClick={() => onChange(page.page + 1)}>Next</button>
    </nav>
  );
}
