import { memo, useId, useLayoutEffect, useRef } from 'react';
import { clamp } from '../../domain/dialMath';
import type { DialView } from '../../dial/useDialController';
import { sectorPath } from './sector';
import './visualTimer.css';

/**
 * Square "visual timer" face: a red disc sector shows the remaining time and shrinks counter-clockwise
 * toward 0 as time passes; minutes run clockwise from 12 o'clock; a knurled center knob turns with it.
 *
 * Layers (bottom → top):
 *  1. sector <svg>  — the only thing redrawn per frame (one path `d`)
 *  2. face   <svg>  — static ticks, numbers, direction arrow, lens glare
 *  3. knob shadow (static) + knob <div will-change:transform> (rotates) + knob lighting (static)
 *
 * viewBox units: footprint radius = 100.
 */
const DISC_R = 70;
const KNOB_R = 19;
const FONT = "'Helvetica Neue', Helvetica, Arial, sans-serif";

export interface VisualTimerProps {
  sizePx: number;
  registerView: (view: DialView) => () => void;
  highlightFootprint?: boolean;
}

export const VisualTimer = memo(function VisualTimer({ sizePx, registerView, highlightFootprint }: VisualTimerProps) {
  const uid = useId().replace(/:/g, '');
  const sectorRef = useRef<SVGPathElement>(null);
  const knobRef = useRef<HTMLDivElement>(null);

  useLayoutEffect(
    () =>
      registerView((deg) => {
        sectorRef.current?.setAttribute('d', sectorPath(clamp(deg, 0, 360), DISC_R));
        if (knobRef.current) knobRef.current.style.transform = `rotate(${deg.toFixed(3)}deg)`;
      }),
    [registerView],
  );

  return (
    <div className="vtimer" style={{ width: sizePx, height: sizePx }}>
      <svg className="vtimer-layer" viewBox="-100 -100 200 200" aria-hidden>
        <defs>
          <radialGradient id={`red${uid}`} gradientUnits="userSpaceOnUse" cx="0" cy="0" r={DISC_R}>
            <stop offset="0" stopColor="#c8141b" />
            <stop offset="0.35" stopColor="#dc1a21" />
            <stop offset="0.93" stopColor="#d5171e" />
            <stop offset="1" stopColor="#b51117" />
          </radialGradient>
        </defs>
        {/* faint print of the disc outline on the face */}
        <circle r={DISC_R} fill="#fafaf9" />
        <path ref={sectorRef} fill={`url(#red${uid})`} />
      </svg>
      <Face uid={uid} />
      <div className="vtimer-knob-shadow" />
      <div className="vtimer-knob" ref={knobRef}>
        <Knob uid={uid} />
      </div>
      <KnobLight uid={uid} />
      {highlightFootprint && <div className="vtimer-footprint-warn" />}
    </div>
  );
});

function Face({ uid }: { uid: string }) {
  const ticks = [];
  const numbers = [];
  for (let m = 0; m < 60; m++) {
    const a = 6 * m;
    const major = m % 5 === 0;
    ticks.push(
      <line
        key={m}
        x1="0"
        y1={-(major ? 42 : 58)}
        x2="0"
        y2={-(DISC_R - 1)}
        stroke="#141414"
        strokeWidth={major ? 1.25 : 0.55}
        transform={`rotate(${a})`}
      />,
    );
    if (major) {
      const rad = (a * Math.PI) / 180;
      numbers.push(
        <text
          key={m}
          x={(Math.sin(rad) * 85).toFixed(2)}
          y={(-Math.cos(rad) * 85).toFixed(2)}
          fill="#121212"
          fontFamily={FONT}
          fontSize="14.5"
          textAnchor="middle"
          dominantBaseline="central"
        >
          {m}
        </text>,
      );
    }
  }
  return (
    <svg className="vtimer-layer vtimer-static" viewBox="-100 -100 200 200" aria-hidden>
      <defs>
        <linearGradient id={`glare${uid}`} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#fff" stopOpacity="0.22" />
          <stop offset="0.38" stopColor="#fff" stopOpacity="0.06" />
          <stop offset="0.39" stopColor="#fff" stopOpacity="0" />
        </linearGradient>
        <radialGradient id={`rim${uid}`} cx="0.5" cy="0.5" r="0.5">
          <stop offset="0.94" stopColor="#000" stopOpacity="0" />
          <stop offset="1" stopColor="#000" stopOpacity="0.12" />
        </radialGradient>
      </defs>
      {ticks}
      {numbers}
      {/* direction cue: 0 → 5 */}
      <path d="M8.5,-84.5 Q16,-87.5 23.5,-84.6" fill="none" stroke="#121212" strokeWidth="1" strokeLinecap="round" transform="rotate(4)" />
      <path d="M23.5,-84.6 l-3.6,-2.2 M23.5,-84.6 l-3.1,2.9" fill="none" stroke="#121212" strokeWidth="1" strokeLinecap="round" transform="rotate(4)" />
      {/* clear lens over the disc */}
      <circle r={DISC_R + 0.5} fill={`url(#glare${uid})`} />
      <circle r={DISC_R + 0.5} fill={`url(#rim${uid})`} />
    </svg>
  );
}

function knurlPath(r: number, depth: number, teeth: number): string {
  const pts: string[] = [];
  for (let i = 0; i < teeth * 2; i++) {
    const a = (i / (teeth * 2)) * Math.PI * 2;
    const rr = i % 2 === 0 ? r : r - depth;
    pts.push(`${(Math.sin(a) * rr).toFixed(2)},${(-Math.cos(a) * rr).toFixed(2)}`);
  }
  return `M${pts.join('L')}Z`;
}
const KNURL = knurlPath(KNOB_R, 1.1, 44);

function Knob({ uid }: { uid: string }) {
  return (
    <svg className="vtimer-layer" viewBox="-100 -100 200 200" aria-hidden>
      <defs>
        <radialGradient id={`kb${uid}`} cx="0.5" cy="0.5" r="0.5">
          <stop offset="0" stopColor="#ffffff" />
          <stop offset="0.8" stopColor="#f6f6f5" />
          <stop offset="1" stopColor="#dcdcda" />
        </radialGradient>
      </defs>
      <path d={KNURL} fill={`url(#kb${uid})`} stroke="#c9c9c6" strokeWidth="0.35" strokeLinejoin="round" />
      <circle r={KNOB_R - 3.2} fill="#fdfdfc" stroke="#e6e6e3" strokeWidth="0.5" />
    </svg>
  );
}

/** Static lighting over the knob so highlights stay put while it turns. */
function KnobLight({ uid }: { uid: string }) {
  return (
    <svg className="vtimer-layer vtimer-static" viewBox="-100 -100 200 200" aria-hidden>
      <defs>
        <radialGradient id={`kl${uid}`} cx="0.32" cy="0.28" r="0.8">
          <stop offset="0" stopColor="#fff" stopOpacity="0.7" />
          <stop offset="0.5" stopColor="#fff" stopOpacity="0" />
          <stop offset="1" stopColor="#000" stopOpacity="0.14" />
        </radialGradient>
      </defs>
      <circle r={KNOB_R} fill={`url(#kl${uid})`} />
    </svg>
  );
}
