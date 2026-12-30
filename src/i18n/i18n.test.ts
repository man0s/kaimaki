import { expect, it } from 'vitest';
import type { Messages } from './en';

const files = import.meta.glob<Record<string, Messages>>(['./*.ts', '!./*.test.ts'], { eager: true });
const languages = Object.entries(files).map(([path, words]) => [path.slice(2, -3), Object.values(words)[0]!] as const);

/** Every text of a language, with the functions called for many numbers. */
function texts(value: unknown, path = ''): [string, string][] {
  if (typeof value === 'string') return [[path, value]];
  if (typeof value === 'function') return [0, 0.5, 1, 2, 3, 5, 11, 20, 21, 25, 102].flatMap((n) => texts(value(n, n, n), `${path}(${n})`));
  return Object.entries(value as object).flatMap(([key, v]) => texts(v, `${path}.${key}`));
}

it('has twenty languages', () => expect(languages).toHaveLength(20));

it.each(languages)('%s has a proper text everywhere', (_, words) => {
  for (const [path, text] of texts(words)) {
    expect(text.trim(), path).not.toBe('');
    expect(text, path).not.toMatch(/undefined|NaN|\[object|\$\{/);
  }
  expect(words.freddo.steps.milk[1]).toContain('{milk}');
  expect(words.setup.love).toContain('♥');
});
