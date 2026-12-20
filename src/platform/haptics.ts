/**
 * Haptics seam. Web: navigator.vibrate. Native (later): swap the implementation for Capacitor Haptics.
 */
export interface Haptics {
  tick(ms: number): void;
  pattern(pattern: number[]): void;
}

function vibrate(p: number | number[]): void {
  try {
    if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
      navigator.vibrate(p);
    }
  } catch {
    // Unsupported or blocked: haptics are a bonus, the visual detent is the primary feedback.
  }
}

export const webHaptics: Haptics = {
  tick: (ms) => vibrate(Math.round(ms)),
  pattern: (p) => vibrate(p),
};
