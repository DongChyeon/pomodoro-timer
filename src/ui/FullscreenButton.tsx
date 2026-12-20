import { useEffect, useState } from 'react';

/**
 * Browser chrome (address bar + system nav bar) eats ~1/3 of the cover screen. Fullscreen gives the
 * app the whole 948x1048 panel, matching the device profile geometry. Requires a user gesture, so
 * it is a button; the installed PWA (M5) will open fullscreen by itself.
 */
export function FullscreenButton() {
  const [isFull, setIsFull] = useState(() => Boolean(document.fullscreenElement));
  useEffect(() => {
    const onChange = () => setIsFull(Boolean(document.fullscreenElement));
    document.addEventListener('fullscreenchange', onChange);
    return () => document.removeEventListener('fullscreenchange', onChange);
  }, []);
  if (isFull || !document.fullscreenEnabled) return null;
  return (
    <button
      type="button"
      className="fullscreen-btn"
      aria-label="전체 화면"
      onClick={() => {
        document.documentElement.requestFullscreen({ navigationUI: 'hide' }).catch((err: unknown) => {
          console.warn('[fullscreen] request failed', err);
        });
      }}
    >
      ⛶
    </button>
  );
}
