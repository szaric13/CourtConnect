import { useEffect, useRef, useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api';
import { useSession, useSubscription } from '../session';
import type { ChatMessage } from '../types';
import { ErrorNote } from '../ui';

export function Chat({ matchId, me }: { matchId: number; me: string }) {
  const { connection } = useSession();
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [text, setText] = useState('');
  const [error, setError] = useState<string | null>(null);
  const list = useRef<HTMLOListElement>(null);

  function add(incoming: ChatMessage[]) {
    setMessages((current) =>
      [...new Map([...current, ...incoming].map((m) => [m.id, m])).values()].sort((a, b) => a.id - b.id),
    );
  }

  useEffect(() => {
    api<ChatMessage[]>('GET', `/matches/${matchId}/chat/history`)
      .then((history) => {
        add(history);
        setError(null);
      })
      .catch((e: unknown) => setError(errorMessage(e)));
  }, [matchId, connection]);

  useSubscription<ChatMessage>(`/topic/match/${matchId}/chat`, (message) => add([message]));
  useSubscription<{ message: string }>('/user/queue/errors', ({ message }) => setError(message));

  useEffect(() => {
    list.current?.scrollTo({ top: list.current.scrollHeight });
  }, [messages]);

  function send(event: FormEvent) {
    event.preventDefault();
    const content = text.trim();
    if (!content || !connection) return;
    connection.client.publish({
      destination: '/app/chat.sendMessage',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ matchId, content }),
    });
    setText('');
    setError(null);
  }

  return (
    <section className="panel chat" aria-label="Chat">
      <h2>Chat</h2>
      <ol ref={list} tabIndex={0} aria-label="Messages" aria-live="polite">
        {messages.length === 0 && <li className="muted">Say hi to the other players.</li>}
        {messages.map((message) => (
          <li key={message.id} className={message.username === me ? 'mine' : undefined}>
            <b>{message.username}</b>
            <time dateTime={message.timestamp}>
              {new Date(message.timestamp).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' })}
            </time>
            <p>{message.content}</p>
          </li>
        ))}
      </ol>
      <ErrorNote>{error}</ErrorNote>
      <form onSubmit={send}>
        <input aria-label="Message" value={text} maxLength={500} onChange={(e) => setText(e.target.value)} />
        <button className="primary" disabled={!connection || !text.trim()}>Send</button>
      </form>
    </section>
  );
}
