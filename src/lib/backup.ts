import type { Lever } from '../core/diagnose';
import { FREDDO_KINDS, SWEETNESS, type FreddoKind, type Sweetness } from '../core/drinks';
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
const text = (v: unknown): v is string => typeof v === 'string';
const maybe = (v: unknown) => v === undefined || num(v);
const LEVERS: Lever[] = ['none', 'prep', 'finer', 'coarser', 'longer', 'shorter', 'hotter', 'cooler', 'water'];
const isLever = (v: unknown): v is Lever => LEVERS.includes(v as Lever);
export const isRecipe = (v: unknown): v is Recipe =>
  obj(v) && num(v.dose) && v.dose > 0 && num(v.yield) && v.yield > 0 && (v.grind === null || num(v.grind)) && (v.temp === null || num(v.temp));
const isBest = (v: unknown): v is Best => obj(v) && isRecipe(v.recipe) && num(v.time) && typeof v.grinderId === 'string' && typeof v.shotId === 'string' && maybe(v.pre);
const numbers = (v: unknown) => v === undefined || (obj(v) && Object.values(v).every(num));
const isBean = (v: unknown): v is Bean =>
  obj(v) && typeof v.id === 'string' && typeof v.name === 'string' && ['light', 'medium', 'dark'].includes(v.roast as string) &&
  (v.roastedOn === null || typeof v.roastedOn === 'string') && num(v.createdAt) && isRecipe(v.next) &&
  (v.best === undefined || isBest(v.best)) && numbers(v.grinds) && numbers(v.freddoGrind) && maybe(v.freddoTemp) && (v.bag === undefined || (obj(v.bag) && num(v.bag.grams) && num(v.bag.at))) &&
  (v.trying === undefined || (obj(v.trying) && text(v.trying.shotId) && isLever(v.trying.lever) && isRecipe(v.trying.to) && text(v.trying.grinderId)));
const isShot = (v: unknown): v is Shot =>
  obj(v) && typeof v.id === 'string' && typeof v.beanId === 'string' && num(v.at) && num(v.time) && isRecipe(v.recipe) &&
  (v.taste === null || (obj(v.taste) && num(v.taste.balance) && num(v.taste.strength))) &&
  Array.isArray(v.flags) && v.flags.every((f) => ['both', 'drying', 'uneven'].includes(f)) && (v.grinderId === undefined || text(v.grinderId)) &&
  maybe(v.pre) && (v.drink === undefined || v.drink === 'freddo') &&
  (v.trial === undefined || (obj(v.trial) && isLever(v.trial.lever) && text(v.trial.from) && ['better', 'same', 'worse'].includes(v.trial.verdict as string)));
const isGrinder = (v: unknown): v is Grinder =>
  obj(v) && typeof v.id === 'string' && typeof v.name === 'string' && (v.finer === 'lower' || v.finer === 'higher') && num(v.grindStep) && v.grindStep > 0;
const isUsual = (v: unknown) =>
  v === undefined || (obj(v) && (v.freddo === undefined || FREDDO_KINDS.includes(v.freddo as FreddoKind)) &&
  [v.freddoSugar, v.greekSugar].every((s) => s === undefined || SWEETNESS.includes(s as Sweetness)) && (v.cups === undefined || [1, 2, 3, 4].includes(v.cups as number)));
const isSettings = (v: unknown): v is Settings =>
  obj(v) && Array.isArray(v.grinders) && v.grinders.every(isGrinder) && v.grinders.some((g) => g.id === v.grinderId) &&
  typeof v.hasTemp === 'boolean' && num(v.dose) && v.dose > 0 && (v.activeBeanId === null || typeof v.activeBeanId === 'string') &&
  numbers(v.rises) && maybe(v.palate) && maybe(v.pre) && maybe(v.freddo) && maybe(v.freddoDose) && maybe(v.milk) && (v.greek === undefined || (obj(v.greek) && num(v.greek.water) && num(v.greek.coffee))) && isUsual(v.usual) && maybe(v.backupAt);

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
