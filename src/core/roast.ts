import type { Bean, Gear, Recipe, Roast, Shot } from './types';

export interface RoastProfile {
  /** Yield divided by dose */
  ratio: readonly [min: number, start: number, max: number];
  temp: readonly [min: number, start: number, max: number];
  time: readonly [min: number, max: number];
  /** Days after roasting when the beans are usually at their best */
  rest: readonly [min: number, max: number];
}

/** Starting points and limits. Rules of thumb, not laws: taste always wins. */
export const ROASTS: Record<Roast, RoastProfile> = {
  light: { ratio: [2, 2.5, 3], temp: [92, 94, 96], time: [25, 40], rest: [14, 45] },
  medium: { ratio: [1.7, 2, 2.5], temp: [90, 92, 94], time: [24, 34], rest: [8, 35] },
  dark: { ratio: [1.3, 1.8, 2.2], temp: [86, 89, 91], time: [20, 30], rest: [5, 25] },
};

export const round = (value: number, step: number): number =>
  Number((Math.round(value / step) * step).toFixed(3));

export function startRecipe(roast: Roast, dose: number, gear: Gear): Recipe {
  const { ratio, temp } = ROASTS[roast];
  return { dose, yield: round(dose * ratio[1], 0.5), grind: null, temp: gear.hasTemp ? temp[1] : null };
}

/** Changes the dose and keeps the ratio, so the strength stays the same. */
export function scale(recipe: Recipe, dose: number): Recipe {
  return { ...recipe, dose, yield: round((recipe.yield / recipe.dose) * dose, 0.5) };
}

export function daysOffRoast(roastedOn: string | null, now = Date.now()): number | null {
  if (!roastedOn) return null;
  const [y, m, d] = roastedOn.split('-').map(Number);
  if (!y || !m || !d) return null;
  const today = new Date(now);
  const days = Math.round(
    (Date.UTC(today.getFullYear(), today.getMonth(), today.getDate()) - Date.UTC(y, m - 1, d)) / 86_400_000,
  );
  return days >= 0 ? days : null;
}

export function freshness(roast: Roast, days: number): 'resting' | 'ready' | 'fading' {
  const [min, max] = ROASTS[roast].rest;
  return days < min ? 'resting' : days > max ? 'fading' : 'ready';
}

/** Coffee left in the bag. Counts doses only, so a grinder that keeps some makes it a little less. */
export function coffeeLeft(bean: Bean, shots: Shot[]): { grams: number; shots: number } | null {
  if (!bean.bag) return null;
  const { grams, at } = bean.bag;
  const used = shots.filter((s) => s.beanId === bean.id && s.at > at).reduce((sum, s) => sum + s.recipe.dose, 0);
  const left = Math.max(0, round(grams - used, 0.5));
  return { grams: left, shots: Math.floor(left / bean.next.dose) };
}
