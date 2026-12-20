import { useCallback, useState } from 'react';
import { FaceDecor } from './components/VisualTimer/FaceDecor';
import { VisualTimer } from './components/VisualTimer/VisualTimer';
import { DebugPanel } from './debug/DebugPanel';
import { DeviceContext } from './devices/DeviceContext';
import { PROFILES, parseDeviceId, type DeviceId } from './devices/profiles';
import { DEFAULT_FEEL, type FeelParams } from './dial/feelParams';
import { useDialController } from './dial/useDialController';
import { CoverLayout } from './layout/CoverLayout';
import { parseLayoutMode, type LayoutMode } from './layout/dialPlacement';
import { DevicePreview } from './preview/DevicePreview';
import { useSessionState } from './ui/useSessionState';
import { useUrlParam } from './ui/urlParams';
import { FullscreenButton } from './ui/FullscreenButton';
import './app.css';

/** Wide viewports (desktop) get the device-frame preview by default; the real cover screen does not. */
function defaultFrame(): boolean {
  return window.matchMedia('(min-width: 720px) and (min-height: 560px)').matches;
}

export default function App() {
  const [deviceParam, setDeviceParam] = useUrlParam('device');
  const [debugParam] = useUrlParam('debug');
  const [frameParam, setFrameParam] = useUrlParam('frame');
  const [layoutParam, setLayoutParam] = useUrlParam('layout');
  const layout = parseLayoutMode(layoutParam);
  const device = parseDeviceId(deviceParam);
  const debug = debugParam === '1';
  const frame = frameParam === null ? defaultFrame() : frameParam === '1';

  const [overlay, setOverlay] = useSessionState('m1a.overlay', false);
  const [feel, setFeel] = useSessionState<FeelParams>('m1a.feel', DEFAULT_FEEL);
  const [sheetOpen, setSheetOpen] = useState(false);
  const dial = useDialController(feel);

  const renderDial = useCallback(
    (size: number, warn: boolean) => (
      <VisualTimer sizePx={size} registerView={dial.registerView} highlightFootprint={warn} />
    ),
    [dial.registerView],
  );

  const cover = (
    <CoverLayout
      hitRef={dial.hitRef}
      renderDial={renderDial}
      showSafeZones={debug && overlay}
      checkFootprint={debug && overlay}
      light
      decor={<FaceDecor layout={layout} />}
      layout={layout}
    />
  );

  const panel = debug && (
    <DebugPanel
      layout={layout}
      setLayout={(l: LayoutMode) => setLayoutParam(l)}
      device={device}
      setDevice={(d: DeviceId) => setDeviceParam(d)}
      frame={frame}
      setFrame={(f) => setFrameParam(f ? '1' : '0')}
      overlay={overlay}
      setOverlay={setOverlay}
      feel={feel}
      setFeel={setFeel}
      state={dial.state}
      controller={dial.controller}
    />
  );

  return (
    <DeviceContext.Provider value={PROFILES[device]}>
      {frame ? (
        <div className={`app app--preview${debug ? ' app--with-panel' : ''}`} data-dial-state={dial.state}>
          <main className="app-stage">
            <DevicePreview>{cover}</DevicePreview>
          </main>
          {panel && <div className="app-panel">{panel}</div>}
        </div>
      ) : (
        <div className="app app--device" data-dial-state={dial.state}>
          {cover}
          <FullscreenButton />
          {debug && (
            <>
              <button
                type="button"
                className="sheet-toggle"
                aria-label="디버그 패널 열기"
                onClick={() => setSheetOpen((o) => !o)}
              >
                {sheetOpen ? '✕' : '⚙'}
              </button>
              {sheetOpen && <div className="sheet">{panel}</div>}
            </>
          )}
        </div>
      )}
    </DeviceContext.Provider>
  );
}
