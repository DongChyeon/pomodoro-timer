import { circleClearance } from '../devices/geometry';
import type { DeviceId, DeviceProfile } from '../devices/profiles';

/**
 * M1a: hand-placed dial per profile (profile pixel space). Generalized fitDial comes in M1b.
 *
 * `r` is the FOOTPRINT radius: everything the dial draws (number ring included; overshoot is a rotation
 * about the center so it never grows the footprint).
 * Values were found by a grid search maximizing r with >= 10px clearance from the mask edge and
 * every camera obstacle (see dialPlacement.test.ts for the enforced invariants).
 */
export interface Placement {
  cx: number;
  cy: number;
  r: number;
  /** Area reserved for the status indicator (M2), avoiding cameras. */
  statusSlot: { x: number; y: number; w: number; h: number };
}

/** Red disc radius relative to the footprint radius (the grabbable turning surface). */
export const DISC_OF_FOOTPRINT = 0.7;

export const PLACEMENTS: Record<DeviceId, Placement> = {
  flip6: { cx: 426, cy: 294, r: 282, statusSlot: { x: 350, y: 600, w: 330, h: 120 } },
  flip7: { cx: 508, cy: 438, r: 424, statusSlot: { x: 470, y: 880, w: 420, h: 130 } },
  generic: { cx: 400, cy: 400, r: 370, statusSlot: { x: 640, y: 700, w: 130, h: 70 } },
};

/**
 * Minimum dial (number-ring footprint) diameter as a fraction of the mask's inscribed square, for the
 * chosen default layout (hcenter). Flip6 is limited by the (estimated) folder cutout; non-intrusion
 * wins. Re-check after on-device calibration.
 */
export const MIN_DIAL_RATIO: Record<DeviceId, number> = {
  flip6: 0.74,
  flip7: 0.88,
  generic: 0.9,
};

/**
 * Layout modes for comparing how "centered" the dial feels on the cover screen.
 *  - max:     largest dial clear of cameras (the hand-placed table above; may sit off-center)
 *  - hcenter: horizontally centered, vertical position chosen to maximize size (lands slightly
 *             above the middle — the optical center), clear of cameras
 *  - center:  exact screen center, shrunk until clear of cameras
 *  - clip:    exact screen center at the max-mode size; cameras are allowed to cover part of the face
 */
export type LayoutMode = 'max' | 'hcenter' | 'center' | 'clip';
export const LAYOUT_MODES: LayoutMode[] = ['hcenter', 'center', 'clip', 'max'];
export const LAYOUT_LABELS: Record<LayoutMode, string> = {
  hcenter: '가로 중앙 + 살짝 위',
  center: '정중앙 + 카메라 회피',
  clip: '정중앙 + 잘림 허용',
  max: '최대 크기 (이전)',
};

export function parseLayoutMode(v: string | null | undefined): LayoutMode {
  return v === 'max' || v === 'center' || v === 'clip' || v === 'hcenter' ? v : 'hcenter';
}

/** Clearance kept from the mask edge and camera obstacles (profile px). */
export const PLACEMENT_MARGIN = 10;

const cache = new Map<string, Placement>();

export function placementFor(profile: DeviceProfile, mode: LayoutMode): Placement {
  const key = `${profile.id}:${mode}`;
  const hit = cache.get(key);
  if (hit) return hit;
  const base = PLACEMENTS[profile.id];
  const m = profile.displayMask;
  const cx = m.x + m.w / 2;
  const cy = m.y + m.h / 2;
  let pl: Placement;
  switch (mode) {
    case 'max':
      pl = base;
      break;
    case 'hcenter': {
      let best = { cy, r: 0 };
      for (let y = m.y; y <= m.y + m.h; y += 1) {
        const r = circleClearance({ cx, cy: y, r: 0 }, m, profile.obstacles) - PLACEMENT_MARGIN;
        if (r > best.r) best = { cy: y, r };
      }
      pl = { ...base, cx, cy: best.cy, r: Math.floor(best.r) };
      break;
    }
    case 'center': {
      const r = circleClearance({ cx, cy, r: 0 }, m, profile.obstacles) - PLACEMENT_MARGIN;
      pl = { ...base, cx, cy, r: Math.floor(r) };
      break;
    }
    case 'clip': {
      // Same size as max mode, but never larger than what fits the display outline itself.
      const fit = circleClearance({ cx, cy, r: 0 }, m, []) - PLACEMENT_MARGIN;
      pl = { ...base, cx, cy, r: Math.floor(Math.min(base.r, fit)) };
      break;
    }
  }
  cache.set(key, pl);
  return pl;
}
