import { describe, expect, it } from 'vitest';
import { circleClearance, inscribedSquareSide, sdRoundedRect, sdShape } from '../devices/geometry';
import { DEVICE_IDS, PROFILES } from '../devices/profiles';
import { MIN_DIAL_RATIO, PLACEMENTS, placementFor } from './dialPlacement';

describe('dialPlacement (M1a manual placement)', () => {
  for (const id of DEVICE_IDS) {
    const p = PROFILES[id];
    const pl = PLACEMENTS[id];

    it(`${id}: footprint circle is clear of the mask edge and all obstacles (>= 8px)`, () => {
      expect(circleClearance(pl, p.displayMask, p.obstacles)).toBeGreaterThanOrEqual(8);
    });

    it(`${id}: footprint boundary samples stay inside the mask and outside obstacles`, () => {
      for (let i = 0; i < 360; i++) {
        const a = (i * Math.PI) / 180;
        const x = pl.cx + Math.cos(a) * pl.r;
        const y = pl.cy + Math.sin(a) * pl.r;
        expect(sdRoundedRect(x, y, p.displayMask)).toBeLessThan(0);
        for (const o of p.obstacles) expect(sdShape(x, y, o)).toBeGreaterThan(0);
      }
    });

    it(`${id}: default (hcenter) dial diameter meets the recorded minimum ratio`, () => {
      const d = 2 * placementFor(p, 'hcenter').r;
      expect(d / inscribedSquareSide(p.displayMask)).toBeGreaterThanOrEqual(MIN_DIAL_RATIO[id]);
    });

    it(`${id}: status slot avoids obstacles and the dial footprint`, () => {
      const s = pl.statusSlot;
      const corners = [
        [s.x, s.y],
        [s.x + s.w, s.y],
        [s.x, s.y + s.h],
        [s.x + s.w, s.y + s.h],
        [s.x + s.w / 2, s.y],
        [s.x + s.w / 2, s.y + s.h],
      ];
      for (const [x, y] of corners) {
        expect(sdRoundedRect(x, y, p.displayMask)).toBeLessThan(0);
        for (const o of p.obstacles) expect(sdShape(x, y, o)).toBeGreaterThan(0);
      }
      // The slot's top edge is below the dial footprint where they overlap horizontally.
      const nearestX = Math.min(Math.max(pl.cx, s.x), s.x + s.w);
      const nearestY = Math.min(Math.max(pl.cy, s.y), s.y + s.h);
      expect(Math.hypot(nearestX - pl.cx, nearestY - pl.cy)).toBeGreaterThan(pl.r);
    });
  }

  it('flip7 and generic meet the 80% target', () => {
    expect(MIN_DIAL_RATIO.flip7).toBeGreaterThanOrEqual(0.8);
    expect(MIN_DIAL_RATIO.generic).toBeGreaterThanOrEqual(0.8);
  });
});

describe('placementFor (layout comparison modes)', () => {
  for (const id of DEVICE_IDS) {
    const p = PROFILES[id];
    const m = p.displayMask;

    it(`${id}: hcenter is horizontally centered, clear of cameras, and at or above the middle`, () => {
      const pl = placementFor(p, 'hcenter');
      expect(pl.cx).toBe(m.w / 2);
      expect(pl.cy).toBeLessThanOrEqual(m.h / 2);
      expect(circleClearance(pl, m, p.obstacles)).toBeGreaterThanOrEqual(9);
    });

    it(`${id}: center sits at the exact middle and is clear of cameras`, () => {
      const pl = placementFor(p, 'center');
      expect([pl.cx, pl.cy]).toEqual([m.w / 2, m.h / 2]);
      expect(circleClearance(pl, m, p.obstacles)).toBeGreaterThanOrEqual(9);
    });

    it(`${id}: clip sits at the exact middle, inside the display outline, no larger than max`, () => {
      const pl = placementFor(p, 'clip');
      expect([pl.cx, pl.cy]).toEqual([m.w / 2, m.h / 2]);
      expect(circleClearance(pl, m, [])).toBeGreaterThanOrEqual(9);
      expect(pl.r).toBeLessThanOrEqual(PLACEMENTS[id].r);
    });
  }

  it('hcenter costs little size versus max on the Flips', () => {
    expect(placementFor(PROFILES.flip7, 'hcenter').r / PLACEMENTS.flip7.r).toBeGreaterThan(0.97);
    expect(placementFor(PROFILES.flip6, 'hcenter').r / PLACEMENTS.flip6.r).toBeGreaterThan(0.94);
  });
});
