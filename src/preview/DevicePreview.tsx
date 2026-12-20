import { useRef, type ReactNode } from 'react';
import { useDevice } from '../devices/DeviceContext';
import type { Circle } from '../devices/geometry';
import { useElementSize } from '../layout/useElementSize';
import './preview.css';

const BEZEL = 0.045; // phone body around the cover display, as a fraction of display width

/**
 * Desktop dev preview: a folded-flip silhouette with the cover display at true aspect ratio and
 * camera hardware drawn over the obstacle regions. The app renders inside the display box.
 */
export function DevicePreview({ children }: { children: ReactNode }) {
  const p = useDevice();
  const boxRef = useRef<HTMLDivElement>(null);
  const { w, h } = useElementSize(boxRef);
  const pw = p.physicalPx.w;
  const ph = p.physicalPx.h;
  const bez = pw * BEZEL;
  const bodyW = pw + 2 * bez;
  const bodyH = ph + 2 * bez;
  const s = w > 0 && h > 0 ? Math.min((w * 0.92) / bodyW, (h * 0.92) / bodyH) : 0;
  const m = p.displayMask;

  return (
    <div className="preview-box" ref={boxRef}>
      {s > 0 && (
        <div className="phone" style={{ width: bodyW * s, height: bodyH * s, borderRadius: (m.r + bez) * s }}>
          <div
            className="phone-display"
            style={{ left: bez * s, top: bez * s, width: pw * s, height: ph * s, borderRadius: m.r * s }}
          >
            {children}
          </div>
          <svg
            className="phone-hardware"
            style={{ left: bez * s, top: bez * s, width: pw * s, height: ph * s }}
            viewBox={`0 0 ${pw} ${ph}`}
            aria-hidden
          >
            <defs>
              <radialGradient id="lensGlass" cx="0.4" cy="0.35" r="0.7">
                <stop offset="0" stopColor="#3a4250" />
                <stop offset="0.5" stopColor="#0c0f14" />
                <stop offset="1" stopColor="#000" />
              </radialGradient>
            </defs>
            {p.obstacles.map((o, i) =>
              o.type === 'circle' ? (
                <Lens key={i} c={o} />
              ) : (
                <g key={i}>
                  {/* non-display "folder" cutout: phone body with the dual camera inside */}
                  <rect x={o.x} y={o.y} width={o.w} height={o.h} rx={o.r} fill="#23252a" />
                  <Lens c={{ type: 'circle', cx: o.x + o.w * 0.36, cy: o.y + o.h * 0.42, r: Math.min(o.w, o.h) * 0.24 }} />
                  <Lens c={{ type: 'circle', cx: o.x + o.w * 0.78, cy: o.y + o.h * 0.42, r: Math.min(o.w, o.h) * 0.24 }} />
                </g>
              ),
            )}
          </svg>
        </div>
      )}
    </div>
  );
}

function Lens({ c }: { c: Circle }) {
  return (
    <g>
      <circle cx={c.cx} cy={c.cy} r={c.r} fill="#1b1d21" stroke="#5b6069" strokeWidth={c.r * 0.08} />
      <circle cx={c.cx} cy={c.cy} r={c.r * 0.72} fill="url(#lensGlass)" />
      <circle cx={c.cx - c.r * 0.22} cy={c.cy - c.r * 0.25} r={c.r * 0.12} fill="#9fb4d8" fillOpacity="0.5" />
    </g>
  );
}
