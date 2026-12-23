import { Client, type IMessage } from '@stomp/stompjs';
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { loadSession, saveSession, setSessionExpiredHandler } from './api';
import type { Session } from './types';

interface SessionContextValue {
  session: Session | null;
  signIn: (session: Session) => void;
  signOut: () => void;
  /** The STOMP client while it is connected, otherwise null. A new connection is a new value. */
  connection: { client: Client } | null;
}

const SessionContext = createContext<SessionContextValue | null>(null);

/** Holds the signed-in user and one WebSocket connection shared by all pages. */
export function SessionProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState(loadSession);
  const [connection, setConnection] = useState<{ client: Client } | null>(null);

  const signIn = useCallback((next: Session) => {
    saveSession(next);
    setSession(next);
  }, []);
  const signOut = useCallback(() => {
    saveSession(null);
    setSession(null);
  }, []);

  useEffect(() => setSessionExpiredHandler(signOut), [signOut]);

  const token = session?.token;
  useEffect(() => {
    if (!token) return;
    const client = new Client({
      brokerURL: `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/ws/websocket`,
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 2000,
      onConnect: () => setConnection({ client }),
      onWebSocketClose: () => setConnection(null),
      onStompError: (frame) => {
        if (/token/i.test(frame.headers.message ?? '')) signOut();
      },
    });
    client.activate();
    return () => {
      setConnection(null);
      void client.deactivate();
    };
  }, [token, signOut]);

  const value = useMemo(
    () => ({ session, signIn, signOut, connection }),
    [session, signIn, signOut, connection],
  );
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession() {
  const value = useContext(SessionContext);
  if (!value) throw new Error('useSession must be used inside SessionProvider');
  return value;
}

/** Listens to a destination and subscribes again after every reconnect. Pass null to pause. */
export function useSubscription<T>(destination: string | null, onMessage: (payload: T) => void) {
  const { connection } = useSession();
  const handler = useRef(onMessage);
  useEffect(() => {
    handler.current = onMessage;
  });

  useEffect(() => {
    if (!connection || !destination) return;
    const subscription = connection.client.subscribe(destination, (message: IMessage) =>
      handler.current(JSON.parse(message.body) as T),
    );
    return () => {
      if (connection.client.connected) subscription.unsubscribe();
    };
  }, [connection, destination]);
}
