import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { api, ApiError, errorMessage } from '../api';
import { useSession } from '../session';
import type { Session } from '../types';
import { ErrorNote, Field, useInvalidFieldFocus, usePageTitle } from '../ui';

export function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const { signIn } = useSession();
  const navigate = useNavigate();
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);
  const registering = mode === 'register';
  usePageTitle(registering ? 'Create account' : 'Sign in');
  const fieldErrors = error instanceof ApiError ? error.fieldErrors : {};
  const formRef = useInvalidFieldFocus(error);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError(null);
    try {
      signIn(await api<Session>('POST', `/auth/${mode}`, Object.fromEntries(form)));
      if (registering) navigate('/');
    } catch (e) {
      setError(e);
      setBusy(false);
    }
  }

  return (
    <main className="auth">
      <div className="auth-intro">
        <h1>CourtConnect</h1>
        <p>Find a pickup game, fill the teams and follow every basket live.</p>
      </div>
      <form ref={formRef} onSubmit={submit} className="panel">
        <h2>{registering ? 'Create account' : 'Sign in'}</h2>
        <Field label="Username" error={fieldErrors.username} hint={registering ? '3-30 letters, digits or underscores' : undefined}>
          <input name="username" autoComplete="username" autoCapitalize="none" required />
        </Field>
        {registering && (
          <Field label="Email" error={fieldErrors.email}>
            <input name="email" type="email" autoComplete="email" required />
          </Field>
        )}
        <Field label="Password" error={fieldErrors.password} hint={registering ? 'At least 8 characters' : undefined}>
          <input
            name="password"
            type="password"
            minLength={registering ? 8 : undefined}
            autoComplete={registering ? 'new-password' : 'current-password'}
            required
          />
        </Field>
        <ErrorNote>{error && Object.keys(fieldErrors).length === 0 ? errorMessage(error) : null}</ErrorNote>
        <button className="primary" disabled={busy}>{registering ? 'Create account' : 'Sign in'}</button>
        <p>
          {registering ? <>Already playing? <Link to="/">Sign in</Link></> : <>New here? <Link to="/register">Create account</Link></>}
        </p>
      </form>
    </main>
  );
}
