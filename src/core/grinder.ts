import { round } from './roast';
import type { Gear, Shot } from './types';

/**
 * How one grinder behaves with one bean: ln(time / yield) = a + b * grind.
 * Flow changes by a roughly constant factor per step, which makes the logarithm a straight line.
 */
export interface GrindModel {
  a: number;
  b: number;
  range: readonly [min: number, max: number];
}

/** Learns from your shots, or returns null when they do not show a clear pattern yet. */
export function learnGrinder(shots: Shot[], dose: number, gear: Gear): GrindModel | null {
  const points = shots
    .filter((s) => s.recipe.grind !== null && Math.abs(s.recipe.dose - dose) <= 0.5 && s.time > 5 && s.recipe.yield > 0)
    .filter((s) => !s.flags.includes('uneven') && !s.flags.includes('both'))
    .toSorted((p, q) => q.at - p.at)
    .slice(0, 20)
    .map((s) => ({ x: s.recipe.grind!, y: Math.log(s.time / s.recipe.yield) }));
  if (points.length < 3) return null;

  const mean = (of: (p: { x: number; y: number }) => number) => points.reduce((sum, p) => sum + of(p), 0) / points.length;
  const mx = mean((p) => p.x);
  const my = mean((p) => p.y);
  const spread = mean((p) => (p.x - mx) ** 2);
  if (spread === 0) return null;

  const b = mean((p) => (p.x - mx) * (p.y - my)) / spread;
  // Finer must mean slower. If the data says otherwise, something else changed between the shots.
  if (gear.finer === 'lower' ? b >= 0 : b <= 0) return null;
  const xs = points.map((p) => p.x);
  return { a: my - b * mx, b, range: [Math.min(...xs), Math.max(...xs)] };
}

/** Predicted time, or null too far away from anything you have tried. */
export function predictTime(model: GrindModel, grind: number, yieldGrams: number, gear: Gear): number | null {
  const margin = Math.max(model.range[1] - model.range[0], gear.grindStep);
  if (grind < model.range[0] - margin || grind > model.range[1] + margin) return null;
  return Math.exp(model.a + model.b * grind) * yieldGrams;
}

export function grindFor(model: GrindModel, time: number, yieldGrams: number, gear: Gear): number {
  return round((Math.log(time / yieldGrams) - model.a) / model.b, gear.grindStep);
}
