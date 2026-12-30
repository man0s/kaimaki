import { describe, expect, it } from 'vitest';
import vectors from '../../vectors/diagnose.json';
import { diagnose } from './diagnose';
import { freddoSteps, greekRecipe } from './drinks';
import { grindFor, learnGrinder, predictTime } from './grinder';
import { daysOffRoast, freshness, scale } from './roast';
import { cupTimes, matchTaste, readBlind, readCups } from './senses';
import type { Flag, Gear, Recipe, Roast, Shot } from './types';

const gear: Gear = { finer: 'lower', grindStep: 1, hasTemp: true };
const recipe = (r: (number | null)[]): Recipe => ({ dose: r[0]!, yield: r[1]!, grind: r[2]!, temp: r[3]! });

describe('diagnose', () => {
  it.each(vectors)('$name', (v) => {
    const result = diagnose({
      recipe: recipe(v.recipe),
      time: v.time,
      roast: v.roast as Roast,
      taste: { balance: v.taste[0]!, strength: v.taste[1]! },
      flags: v.flags as Flag[],
      gear: { ...gear, finer: (v.finer ?? 'lower') as Gear['finer'] },
      unevenBefore: v.unevenBefore ?? false,
    });
    const [kind, lever, next] = v.expect as [string, string, (number | null)[]];
    expect([result.kind, result.lever, result.next]).toEqual([kind, lever, recipe(next)]);
  });

  it('never changes more than one thing', () => {
    for (const roast of ['light', 'medium', 'dark'] as const)
      for (let time = 10; time <= 60; time += 5)
        for (let y = 20; y <= 60; y += 4)
          for (let balance = -1; balance <= 1; balance += 0.25)
            for (let strength = -1; strength <= 1; strength += 0.5) {
              const before = recipe([18, y, 10, 91]);
              const { next } = diagnose({ recipe: before, time, roast, taste: { balance, strength }, flags: [], gear });
              const changed = (Object.keys(before) as (keyof Recipe)[]).filter((k) => before[k] !== next[k]);
              expect(changed.length).toBeLessThanOrEqual(1);
            }
  });
});

describe('grinder', () => {
  const shot = (grind: number, time: number, flags: Flag[] = []): Shot => ({
    id: `${grind}-${time}`, beanId: 'b', at: 0, recipe: recipe([18, 36, grind, 92]), time, taste: null, flags,
  });
  const shots = [shot(12, 20), shot(11, 24), shot(10, 28.8)];

  it('learns the time per step and finds the grind for a time', () => {
    const model = learnGrinder(shots, 18, gear)!;
    expect(predictTime(model, 9, 36, gear)).toBeCloseTo(34.56, 1);
    expect(grindFor(model, 29, 36, gear)).toBe(10);
  });
  it('stays silent without a pattern', () => {
    expect(learnGrinder(shots.slice(0, 2), 18, gear)).toBeNull();
    expect(learnGrinder([shot(10, 25), shot(10, 26), shot(10, 27)], 18, gear)).toBeNull();
    expect(learnGrinder([shot(10, 20), shot(11, 25), shot(12, 30)], 18, gear)).toBeNull();
  });
  it('ignores uneven shots and other doses', () => {
    expect(learnGrinder([...shots.slice(0, 2), shot(10, 9, ['uneven'])], 18, gear)).toBeNull();
    expect(learnGrinder(shots, 14, gear)).toBeNull();
  });
  it('does not guess far from what was tried', () => {
    expect(predictTime(learnGrinder(shots, 18, gear)!, 3, 36, gear)).toBeNull();
  });
  it('uses what it learned to size the change', () => {
    const { next } = diagnose({
      recipe: recipe([18, 36, 14, 92]), time: 14, roast: 'medium', taste: { balance: -0.5, strength: 0 }, flags: [], gear,
      model: learnGrinder(shots, 18, gear),
    });
    expect(next.grind).toBe(10);
  });
});

describe('roast', () => {
  it('scales the yield with the dose', () => {
    expect(scale(recipe([18, 36, 10, 92]), 14)).toEqual(recipe([14, 28, 10, 92]));
  });
  it('counts calendar days', () => {
    const now = new Date(2026, 11, 30, 23, 30).getTime();
    expect(daysOffRoast('2026-12-20', now)).toBe(10);
    expect(daysOffRoast('2027-01-05', now)).toBeNull();
    expect(freshness('light', 10)).toBe('resting');
    expect(freshness('medium', 10)).toBe('ready');
  });
});

describe('tasting', () => {
  it('splits the flow in three', () => {
    expect(cupTimes(30)).toEqual([14, 22, 30]);
    expect(cupTimes(24)).toEqual([12, 18, 24]);
  });
  it('notices when sour and bitter are swapped', () => {
    expect(readCups(['sour', 'sweet', 'bitter'])).toBe('clear');
    expect(readCups(['bitter', 'sweet', 'sour'])).toBe('swapped');
    expect(readCups(['bitter', 'bitter', 'bitter'])).toBe('close');
    expect(readBlind(['sour', 'bitter', 'drying'], [false, false, true])).toEqual({ score: 1, swapsSourBitter: true });
    expect(readBlind(['sour', 'drying', 'bitter'], [true, false, false])).toEqual({ score: 1, swapsSourBitter: false });
  });
  it('leads to the matching advice', () => {
    const advise = (m: 'first' | 'second' | 'third' | 'both') => diagnose({ recipe: recipe([18, 36, 10, 92]), time: 28, roast: 'medium', gear, ...matchTaste(m) }).lever;
    expect((['first', 'second', 'third', 'both'] as const).map(advise)).toEqual(['longer', 'none', 'shorter', 'prep']);
  });
});

describe('drinks', () => {
  it('scales Greek coffee with the cups', () => {
    expect(greekRecipe(2, 'medium')).toEqual({ water: 130, coffee: 14, sugar: 2 });
    expect(greekRecipe(1, 'none').sugar).toBe(0);
  });
  it('leaves out the steps you do not need', () => {
    expect(freddoSteps('espresso', 'none')).toEqual(['pull', 'shake', 'strain', 'enjoy']);
    expect(freddoSteps('cappuccino', 'sweet')).toEqual(['pull', 'sugar', 'shake', 'strain', 'milk', 'enjoy']);
  });
});
