import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { api, ApiError, errorMessage } from '../api';
import type { Match } from '../types';
import { ErrorNote, Field, useInvalidFieldFocus, usePageTitle } from '../ui';

/** Tomorrow at 18:00 in the format datetime-local expects. */
function defaultDate() {
  const date = new Date();
  date.setDate(date.getDate() + 1);
  date.setHours(18, 0, 0, 0);
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
}

export function CreateMatchPage() {
  usePageTitle('Create match');
  const navigate = useNavigate();
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);
  const fieldErrors = error instanceof ApiError ? error.fieldErrors : {};
  const formRef = useInvalidFieldFocus(error);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError(null);
    try {
      const match = await api<Match>('POST', '/matches', {
        court: form.get('court'),
        dateTime: new Date(String(form.get('dateTime'))).toISOString(),
        playersNeeded: Number(form.get('playersNeeded')),
        skillLevel: form.get('skillLevel'),
      });
      navigate(`/matches/${match.id}`);
    } catch (e) {
      setError(e);
      setBusy(false);
    }
  }

  return (
    <form ref={formRef} onSubmit={submit} className="panel narrow">
      <h1>Create match</h1>
      <Field label="Court" error={fieldErrors.court}>
        <input name="court" maxLength={100} placeholder="Kalemegdan" required />
      </Field>
      <Field label="Date and time" error={fieldErrors.dateTime}>
        <input name="dateTime" type="datetime-local" max="2099-12-31T23:59" defaultValue={defaultDate()} required />
      </Field>
      <Field label="Players" hint="Including you, 2 to 20" error={fieldErrors.playersNeeded}>
        <input name="playersNeeded" type="number" min={2} max={20} defaultValue={10} required />
      </Field>
      <Field label="Skill level" error={fieldErrors.skillLevel}>
        <select name="skillLevel" defaultValue="INTERMEDIATE">
          <option value="BEGINNER">Beginner</option>
          <option value="INTERMEDIATE">Intermediate</option>
          <option value="ADVANCED">Advanced</option>
        </select>
      </Field>
      <ErrorNote>{error && Object.keys(fieldErrors).length === 0 ? errorMessage(error) : null}</ErrorNote>
      <button className="primary" disabled={busy}>Create match</button>
    </form>
  );
}
