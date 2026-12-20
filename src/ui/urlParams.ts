import { useCallback, useSyncExternalStore } from 'react';

/**
 * URL query params are the only persistence used by M1a overrides (device, layout, debug, frame).
 * Writes use history.replaceState so they survive reloads without touching localStorage (AC-R4).
 */
const listeners = new Set<() => void>();

function subscribe(cb: () => void) {
  listeners.add(cb);
  window.addEventListener('popstate', cb);
  return () => {
    listeners.delete(cb);
    window.removeEventListener('popstate', cb);
  };
}

const getSearch = () => window.location.search;

export function useUrlParam(name: string): [string | null, (v: string | null) => void] {
  const search = useSyncExternalStore(subscribe, getSearch, () => '');
  const value = new URLSearchParams(search).get(name);
  const set = useCallback(
    (v: string | null) => {
      const u = new URL(window.location.href);
      if (v === null) u.searchParams.delete(name);
      else u.searchParams.set(name, v);
      window.history.replaceState(null, '', u);
      listeners.forEach((l) => l());
    },
    [name],
  );
  return [value, set];
}
