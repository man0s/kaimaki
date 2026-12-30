import { FIRST_GRINDER } from '../core/grinder';
import type { Gear, Grinder } from '../core/types';

export interface Settings {
  grinders: Grinder[];
  grinderId: string;
  hasTemp: boolean;
  dose: number;
  activeBeanId: string | null;
  /** Seconds until the foam last rose, by number of cups */
  rises?: Record<number, number>;
  /** Cups named correctly out of three in the last blind tasting */
  palate?: number;
}

/** Before there could be several grinders, the only one was stored as `gear`. */
export type StoredSettings = Settings | (Omit<Settings, 'grinders' | 'grinderId' | 'hasTemp'> & { gear: Gear });

export function upgradeSettings(stored: StoredSettings): Settings {
  if (!('gear' in stored)) return stored;
  const { gear: { finer, grindStep, hasTemp }, ...rest } = stored;
  return { ...rest, hasTemp, grinders: [{ id: FIRST_GRINDER, name: '', finer, grindStep }], grinderId: FIRST_GRINDER };
}
