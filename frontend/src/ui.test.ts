import { expect, test } from 'vitest';
import { formatMessageTime } from './ui';

test('chat messages from earlier days show their date', () => {
  const now = new Date(2026, 6, 20, 0, 30);

  expect(formatMessageTime(new Date(2026, 6, 20, 0, 5).toISOString(), now)).toBe('00:05');
  expect(formatMessageTime(new Date(2026, 6, 19, 23, 55).toISOString(), now)).toBe('19 Jul, 23:55');
});
