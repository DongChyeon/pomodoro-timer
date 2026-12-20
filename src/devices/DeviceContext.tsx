import { createContext, useContext } from 'react';
import { PROFILES, type DeviceProfile } from './profiles';

export const DeviceContext = createContext<DeviceProfile>(PROFILES.generic);

export function useDevice(): DeviceProfile {
  return useContext(DeviceContext);
}
