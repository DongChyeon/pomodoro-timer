import { useCallback, useEffect, useRef, useState, type RefObject } from 'react';
import { DISC_OF_FOOTPRINT } from '../layout/dialPlacement';
import { webHaptics } from '../platform/haptics';
import type { Session } from '../domain/session';
import { rafTicker } from '../ui/ticker';
import { DialController, type DialState } from './DialController';
import type { FeelParams } from './feelParams';

export type DialView = (deg: number) => void;

export interface DialHandle {
  /**
   * The dial component registers how to draw an angle (redraw the sector, turn the knob). It is called with the
   * last angle immediately and on every controller render. Returns an unregister function.
   */
  registerView: (view: DialView) => () => void;
  /** Callback ref for the element receiving pointer input (the dial footprint box). */
  hitRef: (el: HTMLDivElement | null) => void;
  controller: RefObject<DialController | null>;
  /** Discrete UI state only — React never re-renders per frame. */
  state: DialState;
  session: Session | null;
}

/**
 * Binds a DialController to the DOM. The controller is the single writer of the dial's angle (via the
 * registered view);
 * React only receives discrete events (start / cancel / done / state change).
 */
export function useDialController(params: FeelParams): DialHandle {
  const view = useRef<DialView | null>(null);
  const lastAngle = useRef(0);
  const [hitEl, setHitEl] = useState<HTMLDivElement | null>(null);
  const controller = useRef<DialController | null>(null);
  const [state, setState] = useState<DialState>('idle');
  const [session, setSession] = useState<Session | null>(null);
  const initialParams = useRef(params);

  const registerView = useCallback((v: DialView) => {
    view.current = v;
    v(lastAngle.current);
    return () => {
      if (view.current === v) view.current = null;
    };
  }, []);

  useEffect(() => {
    const ctl = new DialController({
      sink: {
        setAngle: (deg) => {
          lastAngle.current = deg;
          view.current?.(deg);
        },
      },
      ticker: rafTicker,
      haptics: webHaptics,
      params: initialParams.current,
      events: {
        onStateChange: setState,
        onStart: setSession,
        onCancel: () => setSession(null),
        onDone: () => setSession(null),
      },
    });
    controller.current = ctl;
    return () => {
      ctl.dispose();
      controller.current = null;
    };
  }, []);

  useEffect(() => {
    controller.current?.setParams(params);
  }, [params]);

  useEffect(() => {
    const el = hitEl;
    if (!el) return;
    // Geometry and pointer id of the ACTIVE grab only; other pointers are ignored entirely.
    let active: { id: number; cx: number; cy: number } | null = null;
    const local = (e: PointerEvent, g: { cx: number; cy: number }) => ({ x: e.clientX - g.cx, y: e.clientY - g.cy });

    const down = (e: PointerEvent) => {
      const ctl = controller.current;
      if (!ctl || active) return;
      // Use the unrotated footprint box, not the rotor (its bounding box changes as it turns).
      const r = el.getBoundingClientRect();
      const g = { cx: r.left + r.width / 2, cy: r.top + r.height / 2 };
      const half = r.width / 2;
      const p = local(e, g);
      if (Math.hypot(p.x, p.y) > half) return; // outside the dial
      if (ctl.pointerDown(e.pointerId, p, half * DISC_OF_FOOTPRINT)) {
        active = { id: e.pointerId, ...g };
        el.setPointerCapture(e.pointerId);
        e.preventDefault();
      }
    };
    const move = (e: PointerEvent) => {
      if (active && e.pointerId === active.id) controller.current?.pointerMove(e.pointerId, local(e, active));
    };
    const end = (e: PointerEvent, cancel: boolean) => {
      if (!active || e.pointerId !== active.id) return;
      active = null;
      if (cancel) controller.current?.pointerCancel(e.pointerId);
      else controller.current?.pointerUp(e.pointerId);
      if (el.hasPointerCapture(e.pointerId)) el.releasePointerCapture(e.pointerId);
    };
    const up = (e: PointerEvent) => end(e, false);
    const cancel = (e: PointerEvent) => end(e, true);
    // Capture lost without pointerup (element removed, system gesture): release at the current angle.
    const lost = (e: PointerEvent) => end(e, true);
    const block = (e: Event) => e.preventDefault();

    el.addEventListener('pointerdown', down);
    el.addEventListener('pointermove', move);
    el.addEventListener('pointerup', up);
    el.addEventListener('pointercancel', cancel);
    el.addEventListener('lostpointercapture', lost);
    el.addEventListener('contextmenu', block);
    el.addEventListener('selectstart', block);
    return () => {
      // Element swapped mid-drag (device/frame toggle remount): do not leave the controller grabbed.
      if (active) controller.current?.pointerCancel(active.id);
      active = null;
      el.removeEventListener('pointerdown', down);
      el.removeEventListener('pointermove', move);
      el.removeEventListener('pointerup', up);
      el.removeEventListener('pointercancel', cancel);
      el.removeEventListener('lostpointercapture', lost);
      el.removeEventListener('contextmenu', block);
      el.removeEventListener('selectstart', block);
    };
  }, [hitEl]);

  return { registerView, hitRef: setHitEl, controller, state, session };
}
