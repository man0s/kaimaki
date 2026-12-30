/** Greek coffee is ordered by its sugar: sketos, me oligi, metrios, glykos. */
export type Sweetness = 'none' | 'little' | 'medium' | 'sweet';
export const SWEETNESS: Sweetness[] = ['none', 'little', 'medium', 'sweet'];
/** Level teaspoons for one cup */
export const SUGAR: Record<Sweetness, number> = { none: 0, little: 0.5, medium: 1, sweet: 2 };

export interface GreekRecipe { water: number; coffee: number; sugar: number }

/** One small cup is about 65 ml of cold water and 7 g of coffee, a heaped teaspoon. */
export function greekRecipe(cups: number, sweetness: Sweetness): GreekRecipe {
  return { water: 65 * cups, coffee: 7 * cups, sugar: SUGAR[sweetness] * cups };
}

export type FreddoKind = 'espresso' | 'cappuccino';
export type FreddoStep = 'pull' | 'sugar' | 'shake' | 'strain' | 'milk' | 'enjoy';
/** Seconds for the steps that run on a clock */
export const FREDDO_TIME = { shake: 20, milk: 30 } as const;
export const FREDDO_MILK = 100; // ml, cold

export function freddoSteps(kind: FreddoKind, sweetness: Sweetness): FreddoStep[] {
  return ['pull', ...(sweetness === 'none' ? [] : ['sugar' as const]), 'shake', 'strain', ...(kind === 'cappuccino' ? ['milk' as const] : []), 'enjoy'];
}

/** Seconds of rest before drinking, so the grounds sink */
export const SETTLE = 120;
