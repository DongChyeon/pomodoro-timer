import { beforeEach, describe, expect, it, vi } from 'vitest';
import { DialController, type DialState } from './DialController';
import type { Session } from '../domain/session';

const R = 100;

/** Point on a circle of radius 80 at `deg` clockwise from 12 o'clock, relative to center. */
function at(deg: number, r = 80) {
  const rad = (deg * Math.PI) / 180;
  return { x: Math.sin(rad) * r, y: -Math.cos(rad) * r };
}

function setup() {
  let now = 1_000_000;
  let frameCb: (() => void) | null = null;
  const angles: number[] = [];
  const states: DialState[] = [];
  const started: Session[] = [];
  const done: Session[] = [];
  const cancel = vi.fn();
  const tick = vi.fn();
  const ctl = new DialController({
    sink: { setAngle: (a) => angles.push(a) },
    ticker: (cb) => {
      frameCb = cb;
      return () => {
        if (frameCb === cb) frameCb = null;
      };
    },
    haptics: { tick, pattern: vi.fn() },
    clock: { now: () => now },
    events: {
      onStart: (s) => started.push(s),
      onDone: (s) => done.push(s),
      onCancel: cancel,
      onStateChange: (s) => states.push(s),
    },
    params: { overshootMs: 0 },
  });
  const advance = (ms: number) => {
    now += ms;
  };
  const step = (ms = 16) => {
    advance(ms);
    frameCb?.();
  };
  /** Slow clockwise drag from `fromDeg` to `toDeg` in 2° steps, 50ms apart, then rest 200ms. */
  const slowWind = (fromDeg: number, toDeg: number, id = 1) => {
    expect(ctl.pointerDown(id, at(fromDeg), R)).toBe(true);
    const dir = Math.sign(toDeg - fromDeg);
    for (let d = fromDeg + 2 * dir; dir > 0 ? d <= toDeg : d >= toDeg; d += 2 * dir) {
      advance(50);
      ctl.pointerMove(id, at(d));
    }
    advance(200);
  };
  return {
    ctl,
    angles,
    states,
    started,
    done,
    cancel,
    tick,
    step,
    advance,
    slowWind,
    hasLoop: () => frameCb !== null,
    now: () => now,
  };
}

describe('DialController', () => {
  let t: ReturnType<typeof setup>;
  beforeEach(() => {
    t = setup();
  });

  it('idle -> dragging -> running on a slow wind, session matches minutes', () => {
    t.slowWind(0, 150); // 25 minutes
    expect(t.ctl.getState()).toBe('dragging');
    t.ctl.pointerUp(1);
    expect(t.ctl.getState()).toBe('running');
    expect(t.started).toHaveLength(1);
    expect(t.started[0].durationMin).toBe(25);
    expect(t.started[0].endAt).toBe(t.now() + 25 * 60_000);
    expect(t.tick).toHaveBeenCalled();
  });

  it('a grab on the center knob turns only after leaving the dead zone (no jump)', () => {
    expect(t.ctl.pointerDown(1, { x: 5, y: -5 }, R)).toBe(true);
    t.advance(16);
    t.ctl.pointerMove(1, { x: 10, y: 8 }); // still inside 25% of R
    expect(t.ctl.getAngle()).toBe(0);
    t.advance(16);
    t.ctl.pointerMove(1, at(90, 40)); // leaves the zone at 90° — anchors, no rotation
    expect(t.ctl.getAngle()).toBe(0);
    for (let d = 92; d <= 120; d += 2) {
      t.advance(50);
      t.ctl.pointerMove(1, at(d, 40));
    }
    expect(t.ctl.getAngle()).toBeCloseTo(30, 5);
    // passing back through the center re-anchors instead of jumping 180°
    t.advance(50);
    t.ctl.pointerMove(1, { x: 0, y: 2 });
    t.advance(50);
    t.ctl.pointerMove(1, at(300, 40));
    expect(t.ctl.getAngle()).toBeCloseTo(30, 5);
  });

  it('tracks only one pointer', () => {
    expect(t.ctl.pointerDown(1, at(0), R)).toBe(true);
    expect(t.ctl.pointerDown(2, at(90), R)).toBe(false);
    t.advance(50);
    t.ctl.pointerMove(2, at(120));
    expect(t.ctl.getAngle()).toBe(0);
  });

  it('release at 0 cancels to idle', () => {
    t.slowWind(0, 2); // < half a minute
    t.ctl.pointerUp(1);
    expect(t.ctl.getState()).toBe('idle');
    expect(t.cancel).toHaveBeenCalledOnce();
    expect(t.started).toHaveLength(0);
  });

  it('pointercancel behaves like release', () => {
    t.slowWind(0, 60);
    t.ctl.pointerCancel(1);
    expect(t.ctl.getState()).toBe('running');
    expect(t.started[0].durationMin).toBe(10);
  });

  it('does not create a session until inertia settles', () => {
    expect(t.ctl.pointerDown(1, at(0), R)).toBe(true);
    for (let d = 10; d <= 90; d += 10) {
      t.advance(16);
      t.ctl.pointerMove(1, at(d)); // ~0.6 deg/ms flick
    }
    t.ctl.pointerUp(1);
    expect(t.ctl.getState()).toBe('inertia');
    expect(t.started).toHaveLength(0);
    let frames = 0;
    while (t.ctl.getState() === 'inertia' && frames < 1000) {
      t.step();
      if (t.ctl.getState() === 'inertia') expect(t.started).toHaveLength(0);
      frames++;
    }
    expect(t.ctl.getState()).toBe('running');
    expect(t.started).toHaveLength(1);
    const a = t.ctl.getAngle();
    expect(a).toBeGreaterThan(90); // kept spinning past the release point
    expect(t.started[0].durationMin).toBe(Math.round(a / 6));
  });

  it('running unwinds from endAt and reaches done, then done -> dragging on grab', () => {
    t.slowWind(0, 6); // 1 minute
    t.ctl.pointerUp(1);
    expect(t.ctl.getState()).toBe('running');
    t.step(30_000);
    expect(t.ctl.getAngle()).toBeCloseTo(3, 5);
    t.step(31_000);
    expect(t.ctl.getState()).toBe('done');
    expect(t.done).toHaveLength(1);
    expect(t.ctl.getAngle()).toBe(0);
    expect(t.hasLoop()).toBe(false);
    expect(t.ctl.pointerDown(2, at(0), R)).toBe(true);
    expect(t.ctl.getState()).toBe('dragging');
  });

  it('re-grab while running re-adjusts; tap without movement resumes the same session', () => {
    t.slowWind(0, 60); // 10 minutes
    t.ctl.pointerUp(1);
    const first = t.started[0];
    t.step(60_000); // 9 minutes left
    expect(t.ctl.pointerDown(2, at(0), R)).toBe(true);
    expect(t.ctl.getAngle()).toBeCloseTo(54, 5);
    t.advance(100);
    t.ctl.pointerUp(2);
    expect(t.ctl.getState()).toBe('running');
    expect(t.ctl.getSession()).toBe(first);
    expect(t.started).toHaveLength(1);

    // Now actually re-adjust down to 0 -> cancel.
    expect(t.ctl.pointerDown(3, at(0), R)).toBe(true);
    for (let d = -2; d >= -60; d -= 2) {
      t.advance(50);
      t.ctl.pointerMove(3, at(d));
    }
    t.advance(200);
    t.ctl.pointerUp(3);
    expect(t.ctl.getState()).toBe('idle');
    expect(t.cancel).toHaveBeenCalled();
  });

  it('does not detent-snap the display before 4px of movement on re-grab', () => {
    t.slowWind(0, 60);
    t.ctl.pointerUp(1);
    t.step(20_000); // 9m40s left -> 58°, between detents
    const before = t.angles.length;
    expect(t.ctl.pointerDown(2, at(0), R)).toBe(true);
    const shown = t.angles[t.angles.length - 1];
    expect(t.angles.length).toBeGreaterThan(before);
    expect(shown).toBeCloseTo(58, 5); // not pulled to 60 or 54
    t.ctl.pointerMove(2, { x: at(0).x + 1, y: at(0).y }); // < 4px
    expect(t.angles[t.angles.length - 1]).not.toBeCloseTo(60, 1);
  });

  it('pointercancel mid-flick settles at the current angle without inertia', () => {
    expect(t.ctl.pointerDown(1, at(0), R)).toBe(true);
    for (let d = 10; d <= 90; d += 10) {
      t.advance(16);
      t.ctl.pointerMove(1, at(d));
    }
    t.ctl.pointerCancel(1);
    expect(t.ctl.getState()).toBe('running');
    expect(t.started[0].durationMin).toBe(15);
  });

  it('records state transitions in order', () => {
    t.slowWind(0, 6);
    t.ctl.pointerUp(1);
    expect(t.states).toEqual(['dragging', 'running']);
  });
});

describe('DialController hard stop', () => {
  it('stays at 360 when winding past 60 and moves back immediately on reversal', () => {
    const t = setup();
    expect(t.ctl.pointerDown(1, at(0), R)).toBe(true);
    for (let d = 2; d <= 420; d += 2) {
      t.advance(50);
      t.ctl.pointerMove(1, at(d));
    }
    expect(t.ctl.getAngle()).toBe(360);
    t.advance(50);
    t.ctl.pointerMove(1, at(416));
    expect(t.ctl.getAngle()).toBe(356);
  });
});
