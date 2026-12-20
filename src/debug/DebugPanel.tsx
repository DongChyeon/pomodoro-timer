import { useEffect, useRef, useState, type RefObject } from 'react';
import type { DialController, DialState } from '../dial/DialController';
import { DEFAULT_FEEL, FEEL_RANGES, type FeelParams } from '../dial/feelParams';
import { webHaptics } from '../platform/haptics';
import { remaining } from '../domain/session';
import { DEVICE_IDS, PROFILES, type DeviceId } from '../devices/profiles';
import { LAYOUT_LABELS, LAYOUT_MODES, type LayoutMode } from '../layout/dialPlacement';
import './debug.css';

export interface DebugPanelProps {
  layout: LayoutMode;
  setLayout: (l: LayoutMode) => void;
  device: DeviceId;
  setDevice: (d: DeviceId) => void;
  frame: boolean;
  setFrame: (f: boolean) => void;
  overlay: boolean;
  setOverlay: (v: boolean) => void;
  feel: FeelParams;
  setFeel: (f: FeelParams) => void;
  state: DialState;
  controller: RefObject<DialController | null>;
}

export function DebugPanel(props: DebugPanelProps) {
  const { feel, setFeel } = props;
  const [copied, setCopied] = useState<string | null>(null);
  const json = JSON.stringify({ layout: props.layout, device: props.device, feel }, null, 2);

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(json);
      setCopied('복사됨');
    } catch {
      // Clipboard API needs a secure context (plain-HTTP LAN fails) — show the text to copy by hand.
      setCopied('manual');
    }
  };

  return (
    <aside className="debug-panel" aria-label="디버그 패널">
      <h2>컨셉 튜닝</h2>

      <fieldset>
        <legend>배치</legend>
        {LAYOUT_MODES.map((l) => (
          <label key={l} className="row">
            <input type="radio" name="layout" checked={props.layout === l} onChange={() => props.setLayout(l)} />
            {LAYOUT_LABELS[l]}
          </label>
        ))}
      </fieldset>


      <fieldset>
        <legend>기기</legend>
        <select value={props.device} onChange={(e) => props.setDevice(e.target.value as DeviceId)}>
          {DEVICE_IDS.map((id) => (
            <option key={id} value={id}>
              {PROFILES[id].label}
            </option>
          ))}
        </select>
        <label className="row">
          <input type="checkbox" checked={props.frame} onChange={(e) => props.setFrame(e.target.checked)} />
          기기 프레임 미리보기
        </label>
        <label className="row">
          <input type="checkbox" checked={props.overlay} onChange={(e) => props.setOverlay(e.target.checked)} />
          Safe-zone 오버레이 + 풋프린트 검사
        </label>
      </fieldset>

      <fieldset>
        <legend>조작감</legend>
        {(Object.keys(FEEL_RANGES) as (keyof FeelParams)[]).map((k) => {
          const r = FEEL_RANGES[k];
          return (
            <label key={k} className="slider">
              <span>
                {r.label} <b>{feel[k]}</b>
              </span>
              <input
                type="range"
                min={r.min}
                max={r.max}
                step={r.step}
                value={feel[k]}
                onChange={(e) => setFeel({ ...feel, [k]: Number(e.target.value) })}
              />
            </label>
          );
        })}
        <div className="row buttons">
          <button type="button" onClick={() => setFeel(DEFAULT_FEEL)}>
            기본값
          </button>
          <button type="button" onClick={() => webHaptics.tick(feel.hapticMs)}>
            진동 테스트
          </button>
          <button type="button" onClick={copy}>
            JSON 복사
          </button>
          {copied === '복사됨' && <span className="ok">복사됨</span>}
        </div>
        {copied === 'manual' && <textarea readOnly value={json} rows={10} onFocus={(e) => e.currentTarget.select()} />}
      </fieldset>

      <Diagnostics state={props.state} controller={props.controller} />
    </aside>
  );
}

/** Device numbers needed to calibrate profiles (M1b) — updated without re-rendering React. */
function Diagnostics({ state, controller }: { state: DialState; controller: RefObject<DialController | null> }) {
  const pre = useRef<HTMLPreElement>(null);
  useEffect(() => {
    const write = () => {
      if (!pre.current) return;
      const dpr = window.devicePixelRatio || 1;
      const s = controller.current?.getSession();
      const rem = s ? remaining(s, Date.now()) : 0;
      const vv = window.visualViewport;
      pre.current.textContent = [
        `state        ${controller.current?.getState() ?? state}`,
        `remaining    ${s ? `${Math.floor(rem / 60000)}:${String(Math.floor((rem % 60000) / 1000)).padStart(2, '0')}` : '-'}`,
        `inner        ${window.innerWidth} x ${window.innerHeight}`,
        `visualVP     ${vv ? `${Math.round(vv.width)} x ${Math.round(vv.height)}` : '-'}`,
        `screen       ${screen.width} x ${screen.height}`,
        `dpr          ${dpr}`,
        `screen x dpr ${Math.round(screen.width * dpr)} x ${Math.round(screen.height * dpr)}`,
        `vibrate      ${'vibrate' in navigator ? 'yes' : 'no'}`,
        `secure ctx   ${window.isSecureContext ? 'yes' : 'no'}`,
      ].join('\n');
    };
    write();
    const id = setInterval(write, 250);
    window.addEventListener('resize', write);
    return () => {
      clearInterval(id);
      window.removeEventListener('resize', write);
    };
  }, [controller, state]);
  return (
    <fieldset>
      <legend>기기 진단</legend>
      <pre ref={pre} className="diag" />
    </fieldset>
  );
}
