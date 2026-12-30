export type Roast = 'light' | 'medium' | 'dark';

/** Things tasted or seen that a point on the taste map cannot express. */
export type Flag = 'both' | 'drying' | 'uneven';

export interface Taste {
  /** -1 sour, 0 balanced, 1 bitter */
  balance: number;
  /** -1 thin, 0 right, 1 too strong */
  strength: number;
}

export interface Recipe {
  /** Dry coffee, grams */
  dose: number;
  /** Espresso in the cup, grams (not millilitres) */
  yield: number;
  /** Number on the grinder, if it has one */
  grind: number | null;
  /** Brew temperature in Celsius, if the machine can set it */
  temp: number | null;
}

export interface Bean {
  id: string;
  name: string;
  roast: Roast;
  /** ISO date, e.g. 2026-12-30 */
  roastedOn: string | null;
  createdAt: number;
  next: Recipe;
}

export interface Shot {
  id: string;
  beanId: string;
  at: number;
  recipe: Recipe;
  /** Seconds from pump on to pump off */
  time: number;
  taste: Taste | null;
  flags: Flag[];
}

export interface Gear {
  /** Which way the number on the grinder moves when you grind finer */
  finer: 'lower' | 'higher';
  grindStep: number;
  hasTemp: boolean;
}
