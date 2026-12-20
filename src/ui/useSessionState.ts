import { useEffect, useState } from 'react';

/** React state mirrored to sessionStorage (allowed for M1a dev overrides; never localStorage). */
export function useSessionState<T>(key: string, initial: T): [T, (v: T) => void] {
  const [value, setValue] = useState<T>(() => {
    try {
      const raw = sessionStorage.getItem(key);
      if (!raw) return initial;
      const parsed = JSON.parse(raw) as T;
      return initial && typeof initial === 'object' ? { ...initial, ...parsed } : parsed;
    } catch {
      return initial;
    }
  });
  useEffect(() => {
    try {
      sessionStorage.setItem(key, JSON.stringify(value));
    } catch {
      // private mode / blocked storage: keep in memory only
    }
  }, [key, value]);
  return [value, setValue];
}
