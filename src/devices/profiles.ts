import type { RoundedRect, Shape } from './geometry';

export type DeviceId = 'flip6' | 'flip7' | 'generic';

export interface DeviceProfile {
  id: DeviceId;
  label: string;
  /** Physical panel resolution (px). All geometry below is in this pixel space. */
  physicalPx: { w: number; h: number };
  /** Visible display outline. */
  displayMask: RoundedRect;
  /** Camera lenses / non-display regions intruding into the mask. */
  obstacles: Shape[];
  /** Where the numbers come from — and how confident we are. */
  source: string;
}

/**
 * NOTE: panel resolutions come from Samsung's published specs. Corner radii and camera positions are
 * ESTIMATES from product imagery (cameras at the lower-left of the cover screen when the phone is held
 * hinge-up). They must be calibrated on a real device with the M1a debug overlay (plan M1b-3).
 */
export const PROFILES: Record<DeviceId, DeviceProfile> = {
  flip6: {
    id: 'flip6',
    label: 'Z Flip6 커버 (3.4")',
    physicalPx: { w: 720, h: 748 },
    displayMask: { type: 'rrect', x: 0, y: 0, w: 720, h: 748, r: 64 },
    // "Folder" shaped Flex Window: the lower-left is cut out around the dual camera.
    obstacles: [{ type: 'rrect', x: -40, y: 548, w: 360, h: 240, r: 56 }],
    source:
      'Resolution 720x748: Samsung Galaxy Z Flip6 spec. Cutout geometry: estimated from product images — VERIFY on device.',
  },
  flip7: {
    id: 'flip7',
    label: 'Z Flip7 커버 (4.1")',
    physicalPx: { w: 948, h: 1048 },
    displayMask: { type: 'rrect', x: 0, y: 0, w: 948, h: 1048, r: 96 },
    // Edge-to-edge FlexWindow with two lens holes at the lower-left.
    obstacles: [
      { type: 'circle', cx: 122, cy: 920, r: 84 },
      { type: 'circle', cx: 318, cy: 920, r: 84 },
    ],
    source:
      'Resolution 948x1048: Samsung Galaxy Z Flip7 spec. Lens positions/radii: estimated from product images — VERIFY on device.',
  },
  generic: {
    id: 'generic',
    label: '범용 정사각형',
    physicalPx: { w: 800, h: 800 },
    displayMask: { type: 'rrect', x: 0, y: 0, w: 800, h: 800, r: 48 },
    obstacles: [],
    source: 'Synthetic fallback profile.',
  },
};

export const DEVICE_IDS = Object.keys(PROFILES) as DeviceId[];

export function parseDeviceId(v: string | null | undefined): DeviceId {
  return v && v in PROFILES ? (v as DeviceId) : 'generic';
}
