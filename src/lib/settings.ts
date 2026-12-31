import type { FreddoKind, Sweetness } from '../core/drinks';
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
  /** Seconds of pre-infusion */
  pre?: number;
  /** Grams of coffee for a freddo, when not the same as for an espresso */
  freddoDose?: number;
  /** Grams of espresso for a freddo */
  freddo?: number;
  /** Millilitres of cold milk on a freddo cappuccino */
  milk?: number;
  /** Water in ml and coffee in g for one cup of Greek coffee */
  greek?: { water: number; coffee: number };
  /** The machine can be heard while a shot runs */
  sound?: boolean;
  /** Greek coffee in hot sand instead of on the stove */
  sand?: boolean;
  /** What you picked last time, so your usual is ready */
  usual?: { freddo?: FreddoKind; freddoSugar?: Sweetness; cups?: number; greekSugar?: Sweetness };
  /** When the last backup was saved, or put off */
  backupAt?: number;
}

/** Before there could be several grinders, the only one was stored as `gear`. */
export type StoredSettings = Settings | (Omit<Settings, 'grinders' | 'grinderId' | 'hasTemp'> & { gear: Gear });

export function upgradeSettings(stored: StoredSettings): Settings {
  if (!('gear' in stored)) return stored;
  const { gear: { finer, grindStep, hasTemp }, ...rest } = stored;
  return { ...rest, hasTemp, grinders: [{ id: FIRST_GRINDER, name: '', finer, grindStep }], grinderId: FIRST_GRINDER };
}
