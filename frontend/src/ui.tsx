import { cloneElement, useCallback, useEffect, useId, useRef, useState, type ReactElement, type ReactNode } from 'react';
import { Link } from 'react-router';
import { api, errorMessage, isNotFound } from './api';
import type { MatchStatus } from './types';

const REFRESH_AFTER = 30_000;

/**
 * Loads data for a page; `reload` fetches it again without clearing what is shown.
 * If another path fails to load, the data of the previous path is not returned.
 * With `autoRefresh` it loads again every 30 seconds while the page is visible.
 */
export function useApi<T>(path: string, { autoRefresh = false } = {}) {
  const [loaded, setLoaded] = useState<{ path: string; data: T } | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let current = true;
    api<T>('GET', path)
      .then((result) => {
        if (!current) return;
        setLoaded({ path, data: result });
        setError(null);
      })
      .catch((e: unknown) => current && setError(e));
    return () => {
      current = false;
    };
  }, [path, version]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);

  // Counts from the last answer, so a slow server is never asked again before it replies
  const answered = loaded !== null || error !== null;
  useEffect(() => {
    if (!autoRefresh || !answered) return;
    let due = false;
    const refresh = () => {
      if (!due || document.visibilityState !== 'visible') return;
      due = false;
      reload();
    };
    const timer = setTimeout(() => {
      due = true;
      refresh();
    }, REFRESH_AFTER);
    document.addEventListener('visibilitychange', refresh);
    return () => {
      clearTimeout(timer);
      document.removeEventListener('visibilitychange', refresh);
    };
  }, [autoRefresh, answered, loaded, error, reload]);

  const outdated = error !== null && loaded?.path !== path;
  return {
    data: loaded && !outdated ? loaded.data : null,
    error: error === null ? null : errorMessage(error),
    notFound: isNotFound(error),
    reload,
  };
}

/** Names the browser tab, so tabs, history and screen readers can tell pages apart. */
export function usePageTitle(title: string | undefined) {
  useEffect(() => {
    document.title = title ? `${title} | CourtConnect` : 'CourtConnect';
  }, [title]);
}

export function ErrorNote({ children, onRetry }: { children: ReactNode; onRetry?: () => void }) {
  if (!children) return null;
  return (
    <>
      <p className="error" role="alert">{children}</p>
      {onRetry && <button type="button" className="retry" onClick={onRetry}>Try again</button>}
    </>
  );
}

/** For addresses that lead nowhere, where trying again would not help. */
export function NotFound({ what }: { what: string }) {
  usePageTitle(`${what} not found`);
  return (
    <div className="empty">
      <h1>{what} not found</h1>
      <p>The link may be wrong or incomplete. <Link to="/">See all matches</Link></p>
    </div>
  );
}

interface FieldProps {
  label: string;
  hint?: string;
  error?: string;
  children: ReactElement<{ id?: string; 'aria-invalid'?: boolean; 'aria-describedby'?: string }>;
}

/** Labels one input and tells screen readers about its hint or error. */
export function Field({ label, hint, error, children }: FieldProps) {
  const id = useId();
  const note = error ?? hint;
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {cloneElement(children, {
        id,
        'aria-invalid': error ? true : undefined,
        'aria-describedby': note ? `${id}-note` : undefined,
      })}
      {note && <small id={`${id}-note`} className={error ? 'error' : undefined}>{note}</small>}
    </div>
  );
}

/** Moves focus to the first field the server refused. Put the returned ref on the form. */
export function useInvalidFieldFocus(error: unknown) {
  const form = useRef<HTMLFormElement>(null);
  useEffect(() => {
    if (error) form.current?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus();
  }, [error]);
  return form;
}

const STATUS_LABELS: Record<MatchStatus, string> = {
  OPEN: 'Open',
  FULL: 'Full',
  LIVE: 'Live',
  FINISHED: 'Finished',
  CANCELLED: 'Cancelled',
};

export function StatusBadge({ status }: { status: MatchStatus }) {
  return <span className={`badge ${status.toLowerCase()}`}>{STATUS_LABELS[status]}</span>;
}

export function formatDate(iso: string) {
  return new Date(iso).toLocaleString('en-GB', {
    weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit',
  });
}

/** The time alone for today, with the date for older days. */
export function formatMessageTime(iso: string, now = new Date()) {
  const date = new Date(iso);
  const time: Intl.DateTimeFormatOptions = { hour: '2-digit', minute: '2-digit' };
  return date.toDateString() === now.toDateString()
    ? date.toLocaleTimeString('en-GB', time)
    : date.toLocaleString('en-GB', { day: 'numeric', month: 'short', ...time });
}

export function capitalize(text: string) {
  return text.charAt(0) + text.slice(1).toLowerCase();
}
