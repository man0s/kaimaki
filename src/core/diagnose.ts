import { grindFor, predictTime, type GrindModel } from './grinder';
import { freshness, ROASTS, round, type RoastProfile } from './roast';
import type { Flag, Gear, Recipe, Roast, Taste } from './types';

export type Kind = 'good' | 'under' | 'over' | 'uneven' | 'weak' | 'strong';
export type Lever = 'none' | 'prep' | 'finer' | 'coarser' | 'longer' | 'shorter' | 'hotter' | 'cooler' | 'water';

/** Why a change should help. The words live in src/i18n. */
export type Why =
  | 'prepAgain' | 'channels' | 'slowSour' | 'fastSour' | 'sourThin' | 'moreWater' | 'moreHeat' | 'atTheEdge' | 'tooLong' | 'drying'
  | 'fastBitter' | 'heavyBitter' | 'lastGrams' | 'lessHeat' | 'shortAlready' | 'weakShorter' | 'weakFiner' | 'strongLonger' | 'strongCoarser' | 'triedAll' | 'good';
export type Note = 'stir' | 'headroom' | 'resting' | 'fading' | 'clean' | 'darkRoast';

/** Limits for another drink than an espresso */
export type Target = Pick<RoastProfile, 'ratio' | 'time'>;

export interface Input {
  recipe: Recipe;
  time: number;
  roast: Roast;
  taste: Taste;
  flags: Flag[];
  gear: Gear;
  daysOffRoast?: number | null;
  /** The shot before this one was uneven too, so careful prep did not solve it */
  unevenBefore?: boolean;
  model?: GrindModel | null;
  /** Changes that made it worse lately */
  avoid?: Lever[];
  /** Replaces the limits of the roast */
  target?: Target;
}

export interface Diagnosis {
  kind: Kind;
  lever: Lever;
  why: Why;
  next: Recipe;
  notes: Note[];
}

const SOUR = -0.2;
const BITTER = 0.2;
const THIN = -0.25;
const HEAVY = 0.25;

/** Turns one tasted shot into one change. Only ever one, or you cannot tell what helped. */
export function diagnose(input: Input): Diagnosis {
  const { recipe, time, roast, taste, flags } = input;
  const { ratio: ratios, temp: temps, time: window } = { ...ROASTS[roast], ...input.target };
  const ratio = recipe.yield / recipe.dose;
  const fast = time < window[0];
  const slow = time > window[1];
  const sour = taste.balance < SOUR;
  const bitter = taste.balance > BITTER;
  const thin = taste.strength < THIN;
  const heavy = taste.strength > HEAVY;
  const canLengthen = ratio < ratios[2] - 0.05;
  const canShorten = ratio > ratios[0] + 0.05;
  const canHeat = recipe.temp !== null && recipe.temp < temps[2];
  const canCool = recipe.temp !== null && recipe.temp > temps[0];
  const size = Math.abs(taste.balance) > 0.6 ? 2 : 1;

  // Every rule that fits, the most likely one first
  const rules: [Kind, Lever, Why][] = [];
  const when = (fits: boolean, ...rule: [Kind, Lever, Why]) => void (fits && rules.push(rule));

  if (flags.includes('both') || flags.includes('uneven')) {
    when(!!input.unevenBefore, 'uneven', 'coarser', 'prepAgain');
    when(true, 'uneven', 'prep', 'channels');
    when(true, 'uneven', 'coarser', 'prepAgain');
  } else if (sour) {
    when(slow, 'uneven', 'coarser', 'slowSour');
    when(fast, 'under', 'finer', 'fastSour');
    when(thin && !slow, 'under', 'finer', 'sourThin');
    when(canLengthen, 'under', 'longer', 'moreWater');
    when(canHeat, 'under', 'hotter', 'moreHeat');
    when(true, 'under', 'water', 'atTheEdge');
  } else if (bitter || flags.includes('drying')) {
    when(slow, 'over', 'coarser', 'tooLong');
    when(flags.includes('drying'), 'over', 'coarser', 'drying');
    when(fast, 'uneven', 'prep', 'fastBitter');
    when(heavy, 'over', 'coarser', 'heavyBitter');
    when(canShorten, 'over', 'shorter', 'lastGrams');
    when(canCool, 'over', 'cooler', 'lessHeat');
    when(true, 'over', 'coarser', 'shortAlready');
  } else if (thin) {
    when(canShorten, 'weak', 'shorter', 'weakShorter');
    when(true, 'weak', 'finer', 'weakFiner');
  } else if (heavy) {
    when(canLengthen, 'strong', 'longer', 'strongLonger');
    when(true, 'strong', 'coarser', 'strongCoarser');
  } else {
    when(true, 'good', 'none', 'good');
  }

  const [kind, lever, reason] = rules.find(([, l]) => !input.avoid?.includes(l)) ?? [rules[0]![0], 'water', 'triedAll'] as const;
  // Ending up at the water because of what you tried is not the same as a recipe at its limits.
  const why = lever === 'water' && rules.some(([, l]) => input.avoid?.includes(l)) ? 'triedAll' : reason;
  return { kind, lever, why, next: apply(input, lever, size), notes: notes(input, kind) };
}

function apply({ recipe, roast, time, gear, model, target: other }: Input, lever: Lever, size: number): Recipe {
  const { ratio, temp, time: window } = { ...ROASTS[roast], ...other };
  const next = { ...recipe };
  switch (lever) {
    case 'finer':
    case 'coarser': {
      if (recipe.grind === null) break;
      const direction = (lever === 'finer') === (gear.finer === 'lower') ? -1 : 1;
      let steps = size;
      if (model && (time < window[0] || time > window[1])) {
        const target = grindFor(model, (window[0] + window[1]) / 2, recipe.yield);
        const learned = Math.round(((target - recipe.grind) * direction) / gear.grindStep);
        // Close to settings you have tried, trust the shots. Further out, go carefully.
        const most = predictTime(model, target, recipe.yield, gear) === null ? 4 : Infinity;
        steps = Math.min(most, Math.max(1, learned));
      }
      next.grind = Math.max(0, round(recipe.grind + direction * steps * gear.grindStep, 0.01));
      break;
    }
    case 'longer':
      next.yield = round(Math.min(recipe.yield + recipe.dose * 0.2 * size, recipe.dose * ratio[2]), 0.5);
      break;
    case 'shorter':
      next.yield = round(Math.max(recipe.yield - recipe.dose * 0.2 * size, recipe.dose * ratio[0]), 0.5);
      break;
    case 'hotter':
      next.temp = Math.min(recipe.temp! + size, temp[2]);
      break;
    case 'cooler':
      next.temp = Math.max(recipe.temp! - size, temp[0]);
      break;
  }
  return next;
}

function notes({ roast, daysOffRoast: days }: Input, kind: Kind): Note[] {
  const list: Note[] = [];
  if (kind === 'uneven') list.push('stir', 'headroom');
  if (days != null && kind !== 'good') {
    const state = freshness(roast, days);
    if (state !== 'ready') list.push(state);
  }
  if (kind === 'over') {
    list.push('clean');
    if (roast === 'dark') list.push('darkRoast');
  }
  return list;
}
