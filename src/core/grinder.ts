import { round } from './roast';
import type { Bean, Best, Gear, Recipe, Shot } from './types';

/** Shots without a grinder came from this one. */
export const FIRST_GRINDER = 'main';

/** Steps that real grinders have. Any other can be typed in. */
export const GRIND_STEPS = [0.05, 0.1, 0.2, 0.25, 0.5, 1, 2, 5];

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

/** The exact setting for a time. Your grinder may not be able to hit it, so count in steps from where you are. */
export function grindFor(model: GrindModel, time: number, yieldGrams: number): number {
  return (Math.log(time / yieldGrams) - model.a) / model.b;
}

/** Moves beans to another grinder. A number means nothing on a different one, so each keeps its own. */
export function onGrinder(bean: Bean, from: string, to: string): Bean {
  if (from === to) return bean;
  const { [to]: grind = null, ...grinds } = bean.grinds ?? {};
  if (bean.next.grind !== null) grinds[from] = bean.next.grind;
  return { ...bean, grinds, next: { ...bean.next, grind } };
}

export interface Drift {
  /** How much sooner the last shots ended */
  seconds: number;
  /** The setting that should bring the time back */
  grind: number;
}

const flow = (s: { time: number; recipe: Recipe }) => Math.log(s.time / s.recipe.yield);
const FASTER = 0.12;

/**
 * Beans run faster as they age. Notices when the last two shots both ran clearly faster than before at the same setting.
 * Expects shots from one grinder.
 */
export function findDrift(shots: Shot[], next: Recipe, gear: Gear, best: Best | null, model: GrindModel | null): Drift | null {
  if (next.grind === null) return null;
  const clean = shots
    .filter((s) => s.time > 5 && !s.flags.includes('uneven') && !s.flags.includes('both'))
    .toSorted((p, q) => q.at - p.at);
  const alike = (r: Recipe) => r.grind === next.grind && Math.abs(r.dose - next.dose) <= 0.5;
  const last = clean.slice(0, 2);
  if (last.length < 2 || !last.every((s) => alike(s.recipe))) return null;
  // Taste wins: a faster shot that is not sour or thin needs no fixing.
  const { taste } = last[0]!;
  if (taste && (taste.balance > 0.2 || (taste.balance >= -0.2 && taste.strength >= -0.25))) return null;

  const earlier = clean.slice(2).filter((s) => alike(s.recipe)).slice(0, 5).map(flow).toSorted((p, q) => p - q);
  const usual = best && alike(best.recipe) ? flow(best) : earlier.length >= 2 ? earlier[Math.floor(earlier.length / 2)]! : null;
  if (usual === null || last.some((s) => flow(s) > usual - FASTER)) return null;

  const now = (flow(last[0]!) + flow(last[1]!)) / 2;
  const steps = model ? Math.min(4, Math.max(1, Math.round((usual - now) / (Math.abs(model.b) * gear.grindStep)))) : 1;
  const grind = Math.max(0, round(next.grind + (gear.finer === 'lower' ? -1 : 1) * steps * gear.grindStep, 0.01));
  return grind === next.grind ? null : { seconds: Math.round((Math.exp(usual) - Math.exp(now)) * next.yield), grind };
}
