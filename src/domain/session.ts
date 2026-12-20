export type SessionKind = 'focus' | 'short' | 'long';

/** A running timer. The dial angle is always derived from `endAt`, never stored. */
export interface Session {
  kind: SessionKind;
  durationMin: number;
  /** Epoch milliseconds when the session ends. */
  endAt: number;
}

export function createSession(kind: SessionKind, durationMin: number, now: number): Session {
  return { kind, durationMin, endAt: now + durationMin * 60_000 };
}

/** Remaining milliseconds, never negative. */
export function remaining(session: Session, now: number): number {
  return Math.max(0, session.endAt - now);
}
