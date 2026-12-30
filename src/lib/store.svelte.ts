import { flushSync } from 'svelte';
import { diagnose, type Diagnosis } from '../core/diagnose';
import { learnGrinder, type GrindModel } from '../core/grinder';
import { daysOffRoast } from '../core/roast';
import type { Bean, Recipe, Shot } from '../core/types';
import type { Backup } from './backup';
import { putMany, putSettings, readAll, removeMany, type Settings } from './db';

const TABS = ['brew', 'freddo', 'greek', 'beans', 'guide', 'cups', 'taste', 'setup'] as const;
export type Tab = (typeof TABS)[number];
const tabFromHash = (): Tab => TABS.find((t) => `#${t}` === location.hash) ?? 'brew';

class App {
  beans = $state<Bean[]>([]);
  shots = $state<Shot[]>([]);
  settings = $state<Settings>({ gear: { finer: 'lower', grindStep: 1, hasTemp: false }, dose: 18, activeBeanId: null });
  /** True while a shot is running: the navigation steps aside */
  brewing = $state(false);
  /** False when the browser refuses to store anything, as some private windows do */
  stored = $state(true);
  tab = $state<Tab>(tabFromHash());
  bean = $derived(this.beans.find((b) => b.id === this.settings.activeBeanId) ?? this.beans[0] ?? null);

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

  model(bean: Bean): GrindModel | null {
    return learnGrinder(this.shotsOf(bean.id), bean.next.dose, this.settings.gear);
  }

  diagnose(shot: Shot): Diagnosis | null {
    const bean = this.beans.find((b) => b.id === shot.beanId);
    if (!bean || !shot.taste) return null;
    const before = this.shots.find((s) => s.beanId === shot.beanId && s.at < shot.at);
    return diagnose({
      ...shot,
      taste: shot.taste,
      roast: bean.roast,
      gear: this.settings.gear,
      daysOffRoast: daysOffRoast(bean.roastedOn, shot.at),
      unevenBefore: before?.flags.some((f) => f !== 'drying') ?? false,
      model: this.model(bean),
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
    await this.saveBean({ ...bean, next: { ...next } });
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
    return { app: 'kaimaki', version: 1, beans: $state.snapshot(this.beans), shots: $state.snapshot(this.shots) };
  }

  async restore({ beans, shots }: Backup) {
    await putMany(beans, shots);
    const all = await readAll();
    this.beans = all.beans.toSorted((a, b) => b.createdAt - a.createdAt);
    this.shots = all.shots.toSorted((a, b) => b.at - a.at);
  }
}

export const app = new App();
