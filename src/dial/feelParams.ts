/** Tunable "feel" parameters. Defaults are starting points to be tuned on the device at the M1a gate. */
export interface FeelParams {
  /** 0..1 — how strongly the displayed dial is pulled toward the nearest minute detent while dragging. */
  detentStrength: number;
  /** Degrees of visual overshoot kick when crossing a detent. */
  overshootDeg: number;
  /** Duration of the overshoot decay in ms. */
  overshootMs: number;
  /** Vibration length per detent in ms (5..60). 12ms was too faint on the Z Flip7 motor. */
  hapticMs: number;
  /** Exponential velocity decay per ms during inertia (higher = stops sooner). */
  inertiaFriction: number;
  /** Finger-to-rotation ratio (1 = dial follows the finger exactly). */
  dragRatio: number;
}

export const DEFAULT_FEEL: FeelParams = {
  detentStrength: 0.55,
  overshootDeg: 1.2,
  overshootMs: 90,
  hapticMs: 25,
  inertiaFriction: 0.0045,
  dragRatio: 1,
};

/** Slider ranges for the debug panel. */
export const FEEL_RANGES: Record<keyof FeelParams, { min: number; max: number; step: number; label: string }> = {
  detentStrength: { min: 0, max: 1, step: 0.05, label: '디텐트 강도' },
  overshootDeg: { min: 0, max: 4, step: 0.1, label: '오버슈트 (°)' },
  overshootMs: { min: 0, max: 300, step: 10, label: '오버슈트 시간 (ms)' },
  hapticMs: { min: 5, max: 60, step: 1, label: '햅틱 (ms)' },
  inertiaFriction: { min: 0.001, max: 0.02, step: 0.0005, label: '관성 마찰' },
  dragRatio: { min: 0.5, max: 1.5, step: 0.05, label: '드래그 비율' },
};
