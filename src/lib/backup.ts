import type { Bean, Recipe, Shot } from '../core/types';

export interface Backup {
  app: 'kaimaki';
  version: 1;
  beans: Bean[];
  shots: Shot[];
}

export class BackupError extends Error {
  constructor(readonly reason: 'foreign' | 'damaged') {
    super(reason);
  }
}

const num = (v: unknown): v is number => typeof v === 'number' && Number.isFinite(v);
const obj = (v: unknown): v is Record<string, unknown> => typeof v === 'object' && v !== null && !Array.isArray(v);
const isRecipe = (v: unknown): v is Recipe =>
  obj(v) && num(v.dose) && v.dose > 0 && num(v.yield) && v.yield > 0 && (v.grind === null || num(v.grind)) && (v.temp === null || num(v.temp));
const isBean = (v: unknown): v is Bean =>
  obj(v) && typeof v.id === 'string' && typeof v.name === 'string' && ['light', 'medium', 'dark'].includes(v.roast as string) &&
  (v.roastedOn === null || typeof v.roastedOn === 'string') && num(v.createdAt) && isRecipe(v.next);
const isShot = (v: unknown): v is Shot =>
  obj(v) && typeof v.id === 'string' && typeof v.beanId === 'string' && num(v.at) && num(v.time) && isRecipe(v.recipe) &&
  (v.taste === null || (obj(v.taste) && num(v.taste.balance) && num(v.taste.strength))) &&
  Array.isArray(v.flags) && v.flags.every((f) => ['both', 'drying', 'uneven'].includes(f));

/** Reads a backup file, or throws without touching anything when it is not one. */
export function parseBackup(text: string): Backup {
  let data: unknown;
  try {
    data = JSON.parse(text);
  } catch {
    throw new BackupError('foreign');
  }
  if (!obj(data) || data.app !== 'kaimaki' || data.version !== 1 || !Array.isArray(data.beans) || !Array.isArray(data.shots))
    throw new BackupError('foreign');
  if (!data.beans.every(isBean) || !data.shots.every(isShot))
    throw new BackupError('damaged');
  return data as unknown as Backup;
}
