import {
  DEG_PER_MINUTE,
  MAX_ANGLE,
  accumulate,
  clamp,
  detentIndex,
  minutesToAngle,
  pointerToAngle,
  snapToDetent,
  unwrapDelta,
  type Point,
} from '../domain/dialMath';
import { createSession, remaining, type Session } from '../domain/session';
import type { Haptics } from '../platform/haptics';
import type { Ticker } from '../ui/ticker';
import { DEFAULT_FEEL, type FeelParams } from './feelParams';

export type DialState = 'idle' | 'dragging' | 'inertia' | 'running' | 'done';

/** Receives the displayed rotation. The controller is the ONLY writer of the dial transform. */
export interface DialSink {
  setAngle(deg: number): void;
}

export interface DialEvents {
  onStart?(session: Session): void;
  onCancel?(): void;
  onDone?(session: Session): void;
  onStateChange?(state: DialState): void;
}

export interface Clock {
  now(): number;
}

export interface DialControllerOptions {
  sink: DialSink;
  ticker: Ticker;
  haptics: Haptics;
  clock?: Clock;
  events?: DialEvents;
  params?: Partial<FeelParams>;
}

/**
 * Inside this fraction of the radius the pointer angle is unstable. A grab that starts there (e.g. on
 * the center knob) is accepted but only starts turning once the finger leaves the zone; passing back
 * through it re-anchors instead of jumping.
 */
export const DEAD_ZONE = 0.25;
/** Pointer travel (px) before detent snapping engages after a grab. */
export const SNAP_ENGAGE_PX = 4;
/** Release speed (deg/ms) above which the dial keeps spinning with inertia. */
export const INERTIA_MIN_SPEED = 0.12;
/** Inertia ends when speed drops below this (deg/ms). */
export const INERTIA_STOP_SPEED = 0.015;
/** If the finger rested this long before release, the release speed is treated as 0. */
export const RELEASE_STALE_MS = 80;

interface Grab {
  id: number;
  start: Point;
  /** null while the pointer is inside the dead zone (no stable angle yet). */
  prevAngle: number | null;
  deadRadius: number;
  lastMoveAt: number;
  velocity: number; // deg/ms
  moved: boolean;
  resumable: Session | null;
}

export class DialController {
  private readonly sink: DialSink;
  private readonly ticker: Ticker;
  private readonly haptics: Haptics;
  private readonly clock: Clock;
  private readonly events: DialEvents;
  private params: FeelParams;

  private state: DialState = 'idle';
  private total = 0;
  private session: Session | null = null;
  private grab: Grab | null = null;
  private inertiaVelocity = 0;
  private lastFrameAt = 0;
  private lastDetent = 0;
  private kickDeg = 0;
  private kickAt = 0;
  private stopLoop: (() => void) | null = null;

  constructor(opts: DialControllerOptions) {
    this.sink = opts.sink;
    this.ticker = opts.ticker;
    this.haptics = opts.haptics;
    this.clock = opts.clock ?? { now: () => Date.now() };
    this.events = opts.events ?? {};
    this.params = { ...DEFAULT_FEEL, ...opts.params };
    this.render();
  }

  getState(): DialState {
    return this.state;
  }
  getSession(): Session | null {
    return this.session;
  }
  getAngle(): number {
    return this.total;
  }
  setParams(p: Partial<FeelParams>): void {
    this.params = { ...this.params, ...p };
  }

  /**
   * @param p pointer position relative to the dial center (px)
   * @param radius rotating ring radius (px)
   * @returns whether the grab was accepted
   */
  pointerDown(id: number, p: Point, radius: number): boolean {
    if (this.grab) return false; // single pointer only
    if (this.state === 'inertia') return false;
    const deadRadius = radius * DEAD_ZONE;

    const now = this.clock.now();
    let resumable: Session | null = null;
    if (this.state === 'running' && this.session) {
      // Continue from the exact (non-detented) current angle.
      this.total = minutesToAngle(remaining(this.session, now) / 60_000);
      resumable = this.session;
    }
    this.grab = {
      id,
      start: p,
      prevAngle: Math.hypot(p.x, p.y) < deadRadius ? null : pointerToAngle(ORIGIN, p),
      deadRadius,
      lastMoveAt: now,
      velocity: 0,
      moved: false,
      resumable,
    };
    this.lastDetent = detentIndex(this.total);
    this.setState('dragging');
    this.render();
    return true;
  }

  pointerMove(id: number, p: Point): void {
    const g = this.grab;
    if (!g || g.id !== id || this.state !== 'dragging') return;
    const now = this.clock.now();
    if (!g.moved && Math.hypot(p.x - g.start.x, p.y - g.start.y) >= SNAP_ENGAGE_PX) {
      g.moved = true;
      this.lastDetent = detentIndex(this.total);
    }
    if (Math.hypot(p.x, p.y) < g.deadRadius) {
      g.prevAngle = null; // re-anchor when the finger comes back out
      g.lastMoveAt = now;
      return;
    }
    const a = pointerToAngle(ORIGIN, p);
    if (g.prevAngle === null) {
      g.prevAngle = a;
      g.lastMoveAt = now;
      return;
    }
    const delta = unwrapDelta(g.prevAngle, a) * this.params.dragRatio;
    g.prevAngle = a; // re-anchor every event
    const before = this.total;
    this.total = accumulate(this.total, delta);
    const dt = Math.max(1, now - g.lastMoveAt);
    const applied = this.total - before;
    g.velocity = 0.6 * (applied / dt) + 0.4 * g.velocity;
    g.lastMoveAt = now;
    if (g.moved) this.checkDetent(now);
    this.render();
  }

  pointerUp(id: number): void {
    const g = this.grab;
    if (!g || g.id !== id) return;
    this.grab = null;
    const now = this.clock.now();

    if (!g.moved && g.resumable) {
      // A tap on a running dial: resume untouched.
      this.session = g.resumable;
      this.setState('running');
      this.ensureLoop();
      return;
    }

    const v = now - g.lastMoveAt > RELEASE_STALE_MS ? 0 : g.velocity;
    if (Math.abs(v) >= INERTIA_MIN_SPEED) {
      this.inertiaVelocity = v;
      this.lastFrameAt = now;
      this.setState('inertia');
      this.ensureLoop();
      return;
    }
    this.settle(now);
  }

  /** A cancelled gesture releases at the current angle — never flings into inertia. */
  pointerCancel(id: number): void {
    if (this.grab && this.grab.id === id) this.grab.velocity = 0;
    this.pointerUp(id);
  }

  /** Stop everything (e.g. on unmount). */
  dispose(): void {
    this.stopLoop?.();
    this.stopLoop = null;
  }

  // ---- internals ----

  private settle(now: number): void {
    this.total = snapToDetent(this.total);
    const minutes = Math.round(this.total / DEG_PER_MINUTE);
    if (minutes <= 0) {
      this.total = 0;
      this.session = null;
      this.setState('idle');
      this.render();
      this.events.onCancel?.();
      return;
    }
    this.session = createSession('focus', minutes, now) // M2 picks the kind from the cycle;
    this.setState('running');
    this.render();
    this.events.onStart?.(this.session);
    this.ensureLoop();
  }

  private checkDetent(now: number): void {
    const idx = detentIndex(this.total);
    if (idx !== this.lastDetent) {
      const dir = Math.sign(idx - this.lastDetent);
      this.lastDetent = idx;
      this.haptics.tick(this.params.hapticMs);
      this.kickDeg = dir * this.params.overshootDeg;
      this.kickAt = now;
      this.ensureLoop();
    }
  }

  private kickOffset(now: number): number {
    if (this.kickDeg === 0 || this.params.overshootMs <= 0) return 0;
    const t = (now - this.kickAt) / this.params.overshootMs;
    if (t >= 1) {
      this.kickDeg = 0;
      return 0;
    }
    // Damped spring-ish decay: overshoot then settle.
    return this.kickDeg * Math.cos(t * Math.PI) * (1 - t);
  }

  private frame = (): void => {
    const now = this.clock.now();
    if (this.state === 'inertia') {
      const dt = Math.max(0, now - this.lastFrameAt);
      this.lastFrameAt = now;
      const before = this.total;
      this.total = accumulate(this.total, this.inertiaVelocity * dt);
      if (this.total === before && dt > 0) this.inertiaVelocity = 0; // hit a hard stop
      this.inertiaVelocity *= Math.exp(-this.params.inertiaFriction * dt);
      this.checkDetent(now);
      if (Math.abs(this.inertiaVelocity) < INERTIA_STOP_SPEED) {
        this.inertiaVelocity = 0;
        this.settle(now); // session is created only now, after settling
        return;
      }
    } else if (this.state === 'running' && this.session) {
      const rem = remaining(this.session, now);
      this.total = minutesToAngle(rem / 60_000);
      if (rem <= 0) {
        this.total = 0;
        const done = this.session;
        this.setState('done');
        this.render();
        this.events.onDone?.(done);
        this.maybeStopLoop();
        return;
      }
    }
    this.render(now);
    this.maybeStopLoop();
  };

  private ensureLoop(): void {
    if (!this.stopLoop) this.stopLoop = this.ticker(this.frame);
  }

  private maybeStopLoop(): void {
    const animating =
      this.state === 'inertia' || this.state === 'running' || (this.kickDeg !== 0 && this.params.overshootMs > 0);
    if (!animating && this.stopLoop) {
      this.stopLoop();
      this.stopLoop = null;
    }
  }

  private displayAngle(now: number): number {
    let a = this.total;
    if (this.state === 'dragging' && this.grab?.moved) {
      a = snapToDetent(a, DEG_PER_MINUTE, this.params.detentStrength);
    }
    return clamp(a, 0, MAX_ANGLE) + this.kickOffset(now);
  }

  private render(now: number = this.clock.now()): void {
    this.sink.setAngle(this.displayAngle(now));
  }

  private setState(s: DialState): void {
    if (this.state === s) return;
    this.state = s;
    this.events.onStateChange?.(s);
  }
}

const ORIGIN: Point = { x: 0, y: 0 };
