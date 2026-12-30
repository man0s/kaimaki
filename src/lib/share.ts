import { ROASTS } from '../core/roast';
import type { Recipe, Roast } from '../core/types';
import { isRecipe } from './backup';

/** A recipe that travels in a link. It never touches a server: the part after # stays in the browser. */
export interface Shared {
  name: string;
  roast: Roast;
  recipe: Recipe;
  time: number | null;
  /** Name of the grinder, if it has one. The number means nothing without it. */
  grinder: string;
}

export function toLink(shared: Shared, page: string): string {
  const { dose, yield: out, grind, temp } = shared.recipe;
  const bytes = new TextEncoder().encode(JSON.stringify([1, shared.name, shared.roast, dose, out, grind, temp, shared.time, shared.grinder]));
  return `${page}#r=${btoa(String.fromCharCode(...bytes)).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '')}`;
}

/** Reads the part of a link after #. Null when it is not a recipe, or not a sensible one. */
export function fromHash(hash: string): Shared | null {
  if (!hash.startsWith('#r=') || hash.length > 1500) return null;
  try {
    const bytes = Uint8Array.from(atob(hash.slice(3).replaceAll('-', '+').replaceAll('_', '/')), (c) => c.charCodeAt(0));
    const [version, name, roast, dose, out, grind, temp, time, grinder] = JSON.parse(new TextDecoder().decode(bytes)) as unknown[];
    const recipe = { dose, yield: out, grind, temp };
    if (version !== 1 || typeof name !== 'string' || !name.trim() || typeof roast !== 'string' || !Object.hasOwn(ROASTS, roast) || !isRecipe(recipe)) return null;
    if (recipe.dose < 5 || recipe.dose > 30 || recipe.yield < 5 || recipe.yield > 120) return null;
    return {
      name: name.trim().slice(0, 60), roast: roast as Roast, recipe,
      time: typeof time === 'number' && time > 0 && time <= 180 ? Math.round(time) : null,
      grinder: typeof grinder === 'string' ? grinder.slice(0, 30) : '',
    };
  } catch {
    return null;
  }
}
