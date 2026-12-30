import type { Bean, Best, Grinder, Recipe, Shot } from '../core/types';
import type { Settings } from './settings';

export interface Backup {
  app: 'kaimaki';
  version: 1;
  beans: Bean[];
  shots: Shot[];
  /** Missing in older backups */
  settings?: Settings;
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
const isBest = (v: unknown): v is Best => obj(v) && isRecipe(v.recipe) && num(v.time) && typeof v.grinderId === 'string' && typeof v.shotId === 'string';
const numbers = (v: unknown) => v === undefined || (obj(v) && Object.values(v).every(num));
const isBean = (v: unknown): v is Bean =>
  obj(v) && typeof v.id === 'string' && typeof v.name === 'string' && ['light', 'medium', 'dark'].includes(v.roast as string) &&
  (v.roastedOn === null || typeof v.roastedOn === 'string') && num(v.createdAt) && isRecipe(v.next) &&
  (v.best === undefined || isBest(v.best)) && numbers(v.grinds);
const isShot = (v: unknown): v is Shot =>
  obj(v) && typeof v.id === 'string' && typeof v.beanId === 'string' && num(v.at) && num(v.time) && isRecipe(v.recipe) &&
  (v.taste === null || (obj(v.taste) && num(v.taste.balance) && num(v.taste.strength))) &&
  Array.isArray(v.flags) && v.flags.every((f) => ['both', 'drying', 'uneven'].includes(f)) && (v.grinderId === undefined || typeof v.grinderId === 'string');
const isGrinder = (v: unknown): v is Grinder =>
  obj(v) && typeof v.id === 'string' && typeof v.name === 'string' && (v.finer === 'lower' || v.finer === 'higher') && num(v.grindStep) && v.grindStep > 0;
const isSettings = (v: unknown): v is Settings =>
  obj(v) && Array.isArray(v.grinders) && v.grinders.every(isGrinder) && v.grinders.some((g) => g.id === v.grinderId) &&
  typeof v.hasTemp === 'boolean' && num(v.dose) && v.dose > 0 && (v.activeBeanId === null || typeof v.activeBeanId === 'string') &&
  numbers(v.rises) && (v.palate === undefined || num(v.palate));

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
  if (!data.beans.every(isBean) || !data.shots.every(isShot) || (data.settings !== undefined && !isSettings(data.settings)))
    throw new BackupError('damaged');
  return data as unknown as Backup;
}
