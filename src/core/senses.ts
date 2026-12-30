import type { Flag, Taste } from './types';

export type Sense = 'sour' | 'sweet' | 'bitter';
export type Sample = 'sour' | 'bitter' | 'drying';

const SOAK = 6; // seconds before the first drops, which belong to no cup

/** When to change cups so that each one catches a third of the flow, and when to stop. */
export function cupTimes(total: number): readonly [second: number, third: number, stop: number] {
  const part = (total - SOAK) / 3;
  return [Math.round(SOAK + part), Math.round(SOAK + 2 * part), Math.round(total)];
}

/** Early coffee is usually sour and late coffee bitter. Says whether you tasted it that way. */
export function readCups([first, , third]: readonly [Sense, Sense, Sense]): 'clear' | 'swapped' | 'close' {
  if (first === 'sour' && third === 'bitter') return 'clear';
  if (first === 'bitter' && third === 'sour') return 'swapped';
  return 'close';
}

export type Match = 'first' | 'second' | 'third' | 'both';

/** The cup your whole shot reminds you of, as a taste the diagnosis understands. */
export function matchTaste(match: Match): { taste: Taste; flags: Flag[] } {
  const balance = match === 'first' ? -0.5 : match === 'third' ? 0.5 : 0;
  return { taste: { balance, strength: 0 }, flags: match === 'both' ? ['both'] : [] };
}

/** Reads a blind tasting: what you said for each cup, and whether it was right. */
export function readBlind(said: readonly Sample[], right: readonly boolean[]): { score: number; swapsSourBitter: boolean } {
  const wrong = said.filter((_, i) => !right[i]);
  return { score: said.length - wrong.length, swapsSourBitter: wrong.includes('sour') && wrong.includes('bitter') };
}
