import type { Recipe, Taste } from '../core/types';
import { i18n } from './i18n.svelte';

const grams = (n: number) => `${n} g`;

/** The change in numbers, or null when there is no number to change. */
export function change(from: Recipe, to: Recipe): { label: string; from: string; to: string } | null {
  const { t } = i18n;
  if (from.grind !== to.grind) return { label: t.grinder, from: `${from.grind}`, to: `${to.grind}` };
  if (from.yield !== to.yield) return { label: t.inCup, from: grams(from.yield), to: grams(to.yield) };
  if (from.temp !== to.temp) return { label: t.temperature, from: `${from.temp} °C`, to: `${to.temp} °C` };
  return null;
}

export function tasteWords({ balance, strength }: Taste): string {
  const { taste } = i18n.t;
  const much = Math.abs(balance) > 0.6;
  const b = Math.abs(balance) <= 0.2 ? taste.balanced : balance < 0 ? (much ? taste.verySour : taste.bitSour) : much ? taste.veryBitter : taste.bitBitter;
  return b + (Math.abs(strength) <= 0.25 ? '' : strength < 0 ? taste.thin : taste.strong);
}

export const clock = (seconds: number) => `${Math.floor(seconds / 60)}:${String(Math.floor(seconds % 60)).padStart(2, '0')}`;
