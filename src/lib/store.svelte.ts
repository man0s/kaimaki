import { flushSync } from 'svelte';
import { diagnose, type Diagnosis } from '../core/diagnose';
import { findDrift, FIRST_GRINDER, learnGrinder, onGrinder, type Drift, type GrindModel } from '../core/grinder';
import { daysOffRoast } from '../core/roast';
import type { Bean, Gear, Grinder, Recipe, Shot } from '../core/types';
import type { Backup } from './backup';
import { putMany, putSettings, readAll, removeMany } from './db';
import type { Settings } from './settings';

const TABS = ['brew', 'freddo', 'greek', 'beans', 'guide', 'cups', 'taste', 'setup'] as const;
export type Tab = (typeof TABS)[number];
const tabFromHash = (): Tab => TABS.find((t) => `#${t}` === location.hash) ?? 'brew';

class App {
  beans = $state<Bean[]>([]);
  shots = $state<Shot[]>([]);
  settings = $state<Settings>({
    grinders: [{ id: FIRST_GRINDER, name: '', finer: 'lower', grindStep: 1 }], grinderId: FIRST_GRINDER, hasTemp: false, dose: 18, activeBeanId: null,
  });
  /** True while a shot is running: the navigation steps aside */
  brewing = $state(false);
  /** False when the browser refuses to store anything, as some private windows do */
  stored = $state(true);
  tab = $state<Tab>(tabFromHash());
  bean = $derived(this.beans.find((b) => b.id === this.settings.activeBeanId) ?? this.beans[0] ?? null);
  grinder = $derived(this.settings.grinders.find((g) => g.id === this.settings.grinderId) ?? this.settings.grinders[0]!);
  gear = $derived(this.#gear(this.grinder));

  #gear({ finer, grindStep }: Grinder): Gear {
    return { finer, grindStep, hasTemp: this.settings.hasTemp };
  }

  async load() {
    try {
      const { beans, shots, settings } = await readAll();
      this.beans = beans.toSorted((a, b) => b.createdAt - a.createdAt);
      this.shots = shots.toSorted((a, b) => b.at - a.at);
      if (settings) this.settings = settings;
    } catch {
      this.stored = false;
    }
    addEventListener('hashchange', () => {
      const show = () => flushSync(() => (this.tab = tabFromHash()));
      if (document.startViewTransition) document.startViewTransition(show);
      else show();
      scrollTo(0, 0);
    });
  }

  /** Keeps the app usable when saving fails, and says so. */
  async #write(work: Promise<unknown>) {
    try {
      await work;
      this.stored = true;
    } catch {
      this.stored = false;
    }
  }

  shotsOf(beanId: string): Shot[] {
    return this.shots.filter((s) => s.beanId === beanId);
  }

  #shotsOn(bean: Bean, grinderId: string): Shot[] {
    return this.shotsOf(bean.id).filter((s) => (s.grinderId ?? FIRST_GRINDER) === grinderId);
  }

  model(bean: Bean, grinder = this.grinder): GrindModel | null {
    return learnGrinder(this.#shotsOn(bean, grinder.id), bean.next.dose, this.#gear(grinder));
  }

  drift(bean: Bean): Drift | null {
    const best = bean.best?.grinderId === this.grinder.id ? bean.best : null;
    return findDrift(this.#shotsOn(bean, this.grinder.id), bean.next, this.gear, best, this.model(bean));
  }

  diagnose(shot: Shot): Diagnosis | null {
    const bean = this.beans.find((b) => b.id === shot.beanId);
    if (!bean || !shot.taste) return null;
    const grinder = this.settings.grinders.find((g) => g.id === (shot.grinderId ?? FIRST_GRINDER)) ?? this.grinder;
    const before = this.shots.find((s) => s.beanId === shot.beanId && s.at < shot.at);
    return diagnose({
      ...shot,
      taste: shot.taste,
      roast: bean.roast,
      gear: this.#gear(grinder),
      daysOffRoast: daysOffRoast(bean.roastedOn, shot.at),
      unevenBefore: before?.flags.some((f) => f !== 'drying') ?? false,
      model: this.model(bean, grinder),
    });
  }

  async saveSettings(change: Partial<Settings>) {
    Object.assign(this.settings, change);
    await this.#write(putSettings($state.snapshot(this.settings)));
  }

  async saveBean(bean: Bean) {
    const i = this.beans.findIndex((b) => b.id === bean.id);
    if (i < 0) this.beans.unshift(bean);
    else this.beans[i] = bean;
    await this.#write(putMany([$state.snapshot(bean)], []));
    // Ask the browser not to evict the journal when storage runs low.
    if (i < 0) void navigator.storage?.persist?.();
  }

  async setNext(bean: Bean, next: Recipe) {
    await this.saveBean({ ...this.#latest(bean), next: { ...next } });
  }

  #latest(bean: Bean): Bean {
    return this.beans.find((b) => b.id === bean.id) ?? bean;
  }

  /** Goes back to an earlier recipe, and to the grinder it was made on if you still have it. */
  async brewAgain(bean: Bean, recipe: Recipe, grinderId = FIRST_GRINDER) {
    if (this.settings.grinders.some((g) => g.id === grinderId)) await this.useGrinder(grinderId);
    const { grind } = this.#latest(bean).next;
    await this.setNext(bean, { ...recipe, grind: grinderId === this.grinder.id ? recipe.grind : grind });
  }

  async setBest(bean: Bean, shot: Shot | null) {
    const { best: _, ...rest } = this.#latest(bean);
    await this.saveBean(shot ? { ...rest, best: { recipe: { ...shot.recipe }, time: shot.time, grinderId: shot.grinderId ?? FIRST_GRINDER, shotId: shot.id } } : rest);
  }

  /** Follows the beans as they age. The recipe you settled on moves along, or it would be out of date. */
  async followDrift(bean: Bean, { grind }: Drift) {
    const { best, next, ...rest } = this.#latest(bean);
    const moves = best?.grinderId === this.grinder.id && best.recipe.grind === next.grind;
    await this.saveBean({ ...rest, next: { ...next, grind }, ...(best && { best: moves ? { ...best, recipe: { ...best.recipe, grind } } : best }) });
  }

  async setGrinder(change: Partial<Omit<Grinder, 'id'>>) {
    const { id } = this.grinder;
    await this.saveSettings({ grinders: this.settings.grinders.map((g) => (g.id === id ? { ...g, ...change } : g)) });
  }

  async useGrinder(id: string) {
    const from = this.grinder.id;
    if (id === from) return;
    this.beans = this.beans.map((b) => onGrinder(b, from, id));
    this.settings.grinderId = id;
    await this.#write(putMany($state.snapshot(this.beans), [], $state.snapshot(this.settings)));
  }

  async addGrinder() {
    const id = crypto.randomUUID();
    this.settings.grinders.push({ id, name: '', finer: 'lower', grindStep: 1 });
    await this.useGrinder(id);
  }

  async removeGrinder(id: string) {
    const rest = this.settings.grinders.filter((g) => g.id !== id);
    if (!rest.length) return;
    if (this.grinder.id === id) await this.useGrinder(rest[0]!.id);
    await this.saveSettings({ grinders: rest });
  }

  async addShot(shot: Shot) {
    this.shots.unshift(shot);
    await this.#write(putMany([], [$state.snapshot(shot)]));
  }

  async removeShot(id: string) {
    this.shots = this.shots.filter((s) => s.id !== id);
    await this.#write(removeMany([], [id]));
  }

  async removeBean(id: string) {
    const shotIds = this.shotsOf(id).map((s) => s.id);
    this.beans = this.beans.filter((b) => b.id !== id);
    this.shots = this.shots.filter((s) => s.beanId !== id);
    await this.#write(removeMany([id], shotIds));
  }

  backup(): Backup {
    return { app: 'kaimaki', version: 1, beans: $state.snapshot(this.beans), shots: $state.snapshot(this.shots), settings: $state.snapshot(this.settings) };
  }

  async restore({ beans, shots, settings }: Backup) {
    // The numbers of all beans have to belong to the grinder in use afterwards.
    const from = this.grinder.id;
    const to = settings?.grinderId ?? from;
    const ids = new Set(beans.map((b) => b.id));
    const mine = $state.snapshot(this.beans).filter((b) => !ids.has(b.id)).map((b) => onGrinder(b, from, to));
    const theirs = settings ? beans : beans.map((b) => onGrinder(b, FIRST_GRINDER, to));
    const merged: Settings | undefined = settings && {
      ...settings,
      grinders: [...settings.grinders, ...$state.snapshot(this.settings.grinders).filter((g) => !settings.grinders.some((s) => s.id === g.id))],
    };
    await putMany([...mine, ...theirs], shots, merged);
    const all = await readAll();
    if (all.settings) this.settings = all.settings;
    this.beans = all.beans.toSorted((a, b) => b.createdAt - a.createdAt);
    this.shots = all.shots.toSorted((a, b) => b.at - a.at);
  }
}

export const app = new App();
