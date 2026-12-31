import type { Target } from './diagnose';
import { ROASTS } from './roast';
import type { Roast } from './types';

/** Greek coffee is ordered by its sugar: sketos, me oligi, metrios, glykos. */
export type Sweetness = 'none' | 'little' | 'medium' | 'sweet';
export const SWEETNESS: Sweetness[] = ['none', 'little', 'medium', 'sweet'];
/** Level teaspoons for one cup */
export const SUGAR: Record<Sweetness, number> = { none: 0, little: 0.5, medium: 1, sweet: 2 };

/** Level teaspoons for a freddo or a frappé */
export const COLD_SUGAR: Record<Sweetness, number> = { none: 0, little: 1, medium: 2, sweet: 4 };

export interface GreekRecipe { water: number; coffee: number; sugar: number }

/** One small cup is about 65 ml of cold water and 7 g of coffee, a heaped teaspoon. */
export const GREEK_CUP = { water: 65, coffee: 7 };
/** Coffee to water for a Greek coffee */
export const GREEK_RATIO = { from: 8, to: 10 };

export function greekRecipe(cups: number, sweetness: Sweetness, cup = GREEK_CUP): GreekRecipe {
  return { water: cup.water * cups, coffee: cup.coffee * cups, sugar: SUGAR[sweetness] * cups };
}

export type FreddoKind = 'espresso' | 'cappuccino' | 'frappe';
export const FREDDO_KINDS: FreddoKind[] = ['espresso', 'cappuccino', 'frappe'];
export type FreddoStep = 'pull' | 'sugar' | 'shake' | 'strain' | 'milk' | 'enjoy' | 'mix' | 'froth' | 'fill' | 'sip';
/** Seconds for the steps that run on a clock */
export const FREDDO_TIME = { shake: 15, milk: 30, froth: 15 } as const;
/** Coffee to espresso for a freddo. Longer than a usual double, but not weak, because the ice adds water too. */
export const FREDDO_RATIO = { from: 2.5, to: 3 };
/** Grams of espresso for one freddo: 18 g of coffee give 45 g. */
export const freddoYield = (dose: number) => Math.round(dose * FREDDO_RATIO.from);
export const FREDDO_MILK = 100; // ml, cold

export function freddoSteps(kind: FreddoKind, sweetness: Sweetness): FreddoStep[] {
  if (kind === 'frappe') return ['mix', 'froth', 'fill', 'sip'];
  return ['pull', ...(sweetness === 'none' ? [] : ['sugar' as const]), 'shake', 'strain', ...(kind === 'cappuccino' ? ['milk' as const] : []), 'enjoy'];
}

/** How long a shot takes when it runs to another weight at the same grind. The first drops take equally long. */
export function timeFor(time: number, from: number, to: number, soak: number): number {
  return Math.round(soak + ((time - soak) * to) / from);
}

/** Seconds before the first drops fall */
export const SOAK = 5;

/** What to aim for with a freddo: a longer shot, which also takes longer. Without pre-infusion. */
export function freddoTarget(roast: Roast, dose: number, out: number): Target {
  const { ratio, time } = ROASTS[roast];
  const [from, to] = time.map((s) => timeFor(s, dose * ratio[1], out, SOAK));
  return { ratio: [2, FREDDO_RATIO.from, FREDDO_RATIO.to], time: [from!, to!] };
}

/** Level teaspoons of instant coffee for one frappé */
export const FRAPPE_COFFEE = 2;

/** Seconds of rest before drinking, so the grounds sink */
export const SETTLE = 120;
