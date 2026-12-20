import { describe, expect, it } from 'vitest';
import {
  MAX_ANGLE,
  accumulate,
  angleToMinutes,
  detentIndex,
  minutesToAngle,
  pointerToAngle,
  snapToDetent,
  unwrapDelta,
} from './dialMath';

const c = { x: 0, y: 0 };

describe('pointerToAngle', () => {
  it('measures clockwise from 12 o’clock with screen y down', () => {
    expect(pointerToAngle(c, { x: 0, y: -10 })).toBeCloseTo(0);
    expect(pointerToAngle(c, { x: 10, y: 0 })).toBeCloseTo(90);
    expect(pointerToAngle(c, { x: 0, y: 10 })).toBeCloseTo(180);
    expect(pointerToAngle(c, { x: -10, y: 0 })).toBeCloseTo(270);
  });
});

describe('unwrapDelta', () => {
  it('crosses 0/360 without jumping', () => {
    expect(unwrapDelta(359, 1)).toBeCloseTo(2);
    expect(unwrapDelta(1, 359)).toBeCloseTo(-2);
  });
  it('keeps ordinary deltas', () => {
    expect(unwrapDelta(10, 40)).toBeCloseTo(30);
    expect(unwrapDelta(40, 10)).toBeCloseTo(-30);
  });
});

describe('accumulate (hard stops, no wrap)', () => {
  it('stays at 360 when winding past 60 minutes', () => {
    let t = 350;
    t = accumulate(t, 20);
    expect(t).toBe(MAX_ANGLE);
    t = accumulate(t, 90);
    expect(t).toBe(MAX_ANGLE);
  });
  it('stays at 0 when unwinding below zero', () => {
    expect(accumulate(3, -10)).toBe(0);
    expect(accumulate(0, -170)).toBe(0);
  });
  it('moves immediately on reversal after a hard stop (re-anchor)', () => {
    let t = accumulate(360, 45);
    t = accumulate(t, -5);
    expect(t).toBe(355);
    let z = accumulate(0, -45);
    z = accumulate(z, 4);
    expect(z).toBe(4);
  });
});

describe('detents', () => {
  it('snaps to 6° steps', () => {
    expect(snapToDetent(8)).toBe(6);
    expect(snapToDetent(10)).toBe(12);
    expect(detentIndex(29.9)).toBe(5);
  });
  it('partial strength pulls part-way', () => {
    expect(snapToDetent(8, 6, 0.5)).toBeCloseTo(7);
    expect(snapToDetent(8, 6, 0)).toBeCloseTo(8);
  });
});

describe('minutes <-> angle', () => {
  it('round-trips', () => {
    for (const m of [0, 1, 5, 25, 59.5, 60]) {
      expect(angleToMinutes(minutesToAngle(m))).toBeCloseTo(m);
    }
    expect(minutesToAngle(25)).toBe(150);
  });
});
