import { useDevice } from '../../devices/DeviceContext';
import { placementFor, type LayoutMode } from '../../layout/dialPlacement';

/**
 * The white face plate recessed into the casing, plus a status indicator lamp, drawn in profile pixel
 * space. The cover screen's own edge plays the role of the casing.
 */
export function FaceDecor({ layout }: { layout: LayoutMode }) {
  const p = useDevice();
  const m = p.displayMask;
  const inset = Math.round(Math.min(m.w, m.h) * 0.035);
  const pl = placementFor(p, layout);
  // Indicator lamp in the top-right corner of the face plate (cameras are bottom-left on both Flips).
  const ledR = Math.min(m.w, m.h) * 0.018;
  const ledX = m.w - inset - m.r * 0.55 - ledR;
  const ledY = inset + m.r * 0.55 + ledR;
  // Keep the lamp clear of the dial footprint.
  const clear = Math.hypot(ledX - pl.cx, ledY - pl.cy) > pl.r + ledR * 2;
  return (
    <svg
      className="face-decor"
      viewBox={`0 0 ${p.physicalPx.w} ${p.physicalPx.h}`}
      preserveAspectRatio="none"
      aria-hidden
    >
      <defs>
        <linearGradient id="facePlate" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#ffffff" />
          <stop offset="1" stopColor="#f6f6f4" />
        </linearGradient>
        <radialGradient id="ledGlass" cx="0.35" cy="0.3" r="0.75">
          <stop offset="0" stopColor="#f2f2f0" />
          <stop offset="0.45" stopColor="#8d8f8c" />
          <stop offset="1" stopColor="#4a4b49" />
        </radialGradient>
      </defs>
      {/* recessed face plate: soft dark lip on top/left, light lip bottom/right */}
      <rect x={inset} y={inset} width={m.w - 2 * inset} height={m.h - 2 * inset} rx={m.r * 0.7} fill="url(#facePlate)" />
      <rect
        x={inset + 1.5}
        y={inset + 1.5}
        width={m.w - 2 * inset - 3}
        height={m.h - 2 * inset - 3}
        rx={m.r * 0.7}
        fill="none"
        stroke="#000"
        strokeOpacity="0.08"
        strokeWidth="3"
      />
      {clear && (
        <g className="face-led">
          <circle cx={ledX} cy={ledY} r={ledR * 1.35} fill="#d9d9d6" />
          <circle className="face-led-lamp" cx={ledX} cy={ledY} r={ledR} fill="url(#ledGlass)" />
        </g>
      )}
    </svg>
  );
}
