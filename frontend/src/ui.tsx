import { useCallback, useEffect, useState, type ReactNode } from 'react';
import { api, errorMessage } from './api';
import type { MatchStatus } from './types';

/**
 * Loads data for a page; `reload` fetches it again without clearing what is shown.
 * If another path fails to load, the data of the previous path is not returned.
 */
export function useApi<T>(path: string) {
  const [loaded, setLoaded] = useState<{ path: string; data: T } | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [version, setVersion] = useState(0);

  useEffect(() => {
    let current = true;
    api<T>('GET', path)
      .then((result) => {
        if (!current) return;
        setLoaded({ path, data: result });
        setError(null);
      })
      .catch((e: unknown) => current && setError(errorMessage(e)));
    return () => {
      current = false;
    };
  }, [path, version]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  const outdated = error !== null && loaded?.path !== path;
  return { data: loaded && !outdated ? loaded.data : null, error, reload };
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

interface FieldProps {
  label: string;
  hint?: string;
  error?: string;
  children: ReactNode;
}

export function Field({ label, hint, error, children }: FieldProps) {
  return (
    <label className="field">
      <span>{label}</span>
      {children}
      {error ? <small className="error">{error}</small> : hint && <small>{hint}</small>}
    </label>
  );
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

export function capitalize(text: string) {
  return text.charAt(0) + text.slice(1).toLowerCase();
}
