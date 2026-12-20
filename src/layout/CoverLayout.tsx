import { useCallback, useLayoutEffect, useRef, useState, type ReactNode, type RefObject } from 'react';
import { useDevice } from '../devices/DeviceContext';
import { circleClearance } from '../devices/geometry';
import { placementFor, type LayoutMode } from './dialPlacement';
import { useElementSize } from './useElementSize';
import './cover.css';

export interface CoverLayoutProps {
  hitRef: (el: HTMLDivElement | null) => void;
  renderDial: (sizePx: number, footprintWarn: boolean) => ReactNode;
  status?: ReactNode;
  showSafeZones?: boolean;
  checkFootprint?: boolean;
  /** Light (white casing) background instead of the dark default. */
  light?: boolean;
  /** Decoration drawn in profile space under the dial (face plate, indicator, labels). */
  decor?: ReactNode;
  layout: LayoutMode;
}

/**
 * Lays the cover screen out in profile pixel space, scaled to its container (ResizeObserver; never
 * window/vw). The content box is bottom-anchored: cameras sit at the physical bottom, while browser
 * chrome (if any) eats space from the top — so obstacles keep lining up with the real lenses.
 */
export function CoverLayout({ hitRef, renderDial, status, showSafeZones, checkFootprint, light, decor, layout }: CoverLayoutProps) {
  const profile = useDevice();
  const containerRef = useRef<HTMLDivElement>(null);
  const contentRef = useRef<HTMLDivElement>(null);
  const hitEl = useRef<HTMLDivElement | null>(null);
  const setHit = useCallback(
    (el: HTMLDivElement | null) => {
      hitEl.current = el;
      hitRef(el);
    },
    [hitRef],
  );
  const { w, h } = useElementSize(containerRef);
  const pw = profile.physicalPx.w;
  const ph = profile.physicalPx.h;
  const s = w > 0 && h > 0 ? Math.min(w / pw, h / ph) : 0;
  const contentW = pw * s;
  const contentH = ph * s;
  const pl = placementFor(profile, layout);
  const dialSize = 2 * pl.r * s;
  const footprintWarn = useFootprintCheck(Boolean(checkFootprint), hitEl, contentRef, s, `${profile.id}/${layout}`);

  return (
    <div className={`cover-root${light ? ' cover-root--light' : ''}`} ref={containerRef}>
      <div
        className="cover-content"
        ref={contentRef}
        style={{ left: (w - contentW) / 2, top: h - contentH, width: contentW, height: contentH }}
      >
        {decor}
        {!light && <div className="cover-glow" style={{ left: (pl.cx - pl.r * 1.4) * s, top: (pl.cy - pl.r * 1.4) * s, width: pl.r * 2.8 * s, height: pl.r * 2.8 * s }} />}
        <div
          className="dial-hit dial-surface"
          ref={setHit}
          style={{ left: (pl.cx - pl.r) * s, top: (pl.cy - pl.r) * s, width: dialSize, height: dialSize }}
        >
          {renderDial(dialSize, footprintWarn)}
        </div>
        <div
          className={`status-slot${showSafeZones ? ' status-slot--debug' : ''}`}
          style={{
            left: pl.statusSlot.x * s,
            top: pl.statusSlot.y * s,
            width: pl.statusSlot.w * s,
            height: pl.statusSlot.h * s,
          }}
        >
          {status}
        </div>
        {showSafeZones && <SafeZoneOverlay />}
      </div>
    </div>
  );
}

function SafeZoneOverlay() {
  const p = useDevice();
  const m = p.displayMask;
  return (
    <svg
      className="safe-zone-overlay"
      viewBox={`0 0 ${p.physicalPx.w} ${p.physicalPx.h}`}
      preserveAspectRatio="none"
      aria-hidden
    >
      <rect x={m.x} y={m.y} width={m.w} height={m.h} rx={m.r} fill="none" stroke="#ff2d55" strokeWidth="4" strokeDasharray="14 10" />
      {p.obstacles.map((o, i) =>
        o.type === 'circle' ? (
          <circle key={i} cx={o.cx} cy={o.cy} r={o.r} fill="#ff2d55" fillOpacity="0.4" stroke="#ff2d55" strokeWidth="3" />
        ) : (
          <rect key={i} x={o.x} y={o.y} width={o.w} height={o.h} rx={o.r} fill="#ff2d55" fillOpacity="0.4" stroke="#ff2d55" strokeWidth="3" />
        ),
      )}
    </svg>
  );
}

/**
 * Dev check (AC-M1a-1): measures the RENDERED dial footprint and tests it against the profile's
 * mask and obstacles. Overshoot is a rotation about the center, so it never grows the footprint.
 */
function useFootprintCheck(
  enabled: boolean,
  hitRef: RefObject<HTMLDivElement | null>,
  contentRef: RefObject<HTMLDivElement | null>,
  scale: number,
  deviceId: string,
): boolean {
  const profile = useDevice();
  const [warn, setWarn] = useState(false);
  useLayoutEffect(() => {
    if (!enabled || scale <= 0 || !hitRef.current || !contentRef.current) {
      setWarn(false);
      return;
    }
    const d = hitRef.current.getBoundingClientRect();
    const c = contentRef.current.getBoundingClientRect();
    const circle = {
      cx: (d.left + d.width / 2 - c.left) / scale,
      cy: (d.top + d.height / 2 - c.top) / scale,
      r: Math.max(d.width, d.height) / 2 / scale,
    };
    const clearance = circleClearance(circle, profile.displayMask, profile.obstacles);
    const bad = clearance < 0;
    setWarn(bad);
    const msg = `[footprint] ${deviceId}: clearance ${clearance.toFixed(1)}px (profile space)`;
    if (bad) console.warn(`${msg} — dial intrudes into mask/camera zone`);
    else console.info(msg);
  }, [enabled, scale, deviceId, profile, hitRef, contentRef]);
  return warn;
}
