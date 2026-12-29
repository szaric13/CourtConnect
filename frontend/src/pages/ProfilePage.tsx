import { useState, type FormEvent } from 'react';
import { useParams } from 'react-router';
import { api, errorMessage } from '../api';
import { MatchList } from '../MatchList';
import { useSession } from '../session';
import type { MatchSummary, Page, PlayerStats, Position } from '../types';
import { ErrorNote, Field, NotFound, useApi, usePageTitle } from '../ui';

const POSITIONS: Record<Position, string> = {
  PG: 'Point guard',
  SG: 'Shooting guard',
  SF: 'Small forward',
  PF: 'Power forward',
  C: 'Center',
};

export function ProfilePage() {
  const username = useParams().username!;
  return <Profile key={username} username={username} />;
}

function Profile({ username }: { username: string }) {
  usePageTitle(username);
  const { session } = useSession();
  const { data, error, notFound, reload } = useApi<PlayerStats>(`/users/${encodeURIComponent(username)}/stats`);
  const { data: played } = useApi<Page<MatchSummary>>(
    `/matches?player=${encodeURIComponent(username)}&status=FINISHED&order=DESC&size=6`,
  );

  if (notFound) return <NotFound what="Player" />;
  if (!data) return error ? <ErrorNote onRetry={reload}>{error}</ErrorNote> : <p className="muted">Loading profile…</p>;

  const perGame = data.gamesPlayed ? (data.totalPoints / data.gamesPlayed).toFixed(1) : '0.0';
  const facts = [data.position && POSITIONS[data.position], data.heightCm && `${data.heightCm} cm`].filter(Boolean);

  return (
    <>
      <div className="page-head">
        <div>
          <h1>{data.username}</h1>
          <p className="muted">{facts.join(', ') || 'No position or height yet'}</p>
        </div>
      </div>
      <dl className="stats">
        <div><dt>Rating</dt><dd>{data.gamesPlayed ? data.rating.toFixed(1) : '–'}</dd></div>
        <div><dt>Games</dt><dd>{data.gamesPlayed}</dd></div>
        <div><dt>W-D-L</dt><dd>{data.wins}-{data.draws}-{data.losses}</dd></div>
        <div><dt>Points per game</dt><dd>{perGame}</dd></div>
      </dl>
      {played && played.content.length > 0 && (
        <section className="history">
          <h2>Last matches</h2>
          <MatchList matches={played.content} heading="h3" />
        </section>
      )}
      {session?.username === data.username && <ProfileForm profile={data} onSaved={reload} />}
    </>
  );
}

function ProfileForm({ profile, onSaved }: { profile: PlayerStats; onSaved: () => void }) {
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setMessage(null);
    setError(null);
    try {
      await api('PUT', '/users/me', {
        position: form.get('position') || null,
        heightCm: form.get('heightCm') ? Number(form.get('heightCm')) : null,
      });
      setMessage('Profile saved');
      onSaved();
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  return (
    <form onSubmit={submit} className="panel narrow">
      <h2>Edit profile</h2>
      <Field label="Position">
        <select name="position" defaultValue={profile.position ?? ''}>
          <option value="">Not set</option>
          {Object.entries(POSITIONS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </select>
      </Field>
      <Field label="Height in cm">
        <input name="heightCm" type="number" min={100} max={250} defaultValue={profile.heightCm ?? ''} />
      </Field>
      <ErrorNote>{error}</ErrorNote>
      <button className="primary">Save profile</button>
      <span role="status" className="saved">{message}</span>
    </form>
  );
}
