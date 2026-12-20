import { describe, expect, it } from 'vitest';
import { createSession, remaining } from './session';

describe('session', () => {
  it('computes endAt from duration', () => {
    const s = createSession('focus', 25, 1_000);
    expect(s.endAt).toBe(1_000 + 25 * 60_000);
  });
  it('remaining clamps at 0', () => {
    const s = createSession('focus', 1, 0);
    expect(remaining(s, 30_000)).toBe(30_000);
    expect(remaining(s, 60_000)).toBe(0);
    expect(remaining(s, 90_000)).toBe(0);
  });
});
