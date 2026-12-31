import { flushSync } from 'svelte';
import { diagnose, type Diagnosis, type Lever } from '../core/diagnose';
import { findDrift, FIRST_GRINDER, learnGrinder, onGrinder, type Drift, type GrindModel } from '../core/grinder';
import { freddoTarget, freddoYield } from '../core/drinks';
import { coffeeLeft, daysOffRoast, round } from '../core/roast';
import type { Bean, Gear, Grinder, Recipe, Shot, Taste } from '../core/types';
import type { Backup } from './backup';
import { putMany, putSettings, readAll, removeMany } from './db';
import type { Settings } from './settings';
import { fromHash, type Shared } from './share';

const TABS = ['brew', 'freddo', 'greek', 'beans', 'guide', 'cups', 'taste', 'setup'] as const;
export type Tab = (typeof TABS)[number];
const tabFromHash = (): Tab => TABS.find((t) => `#${t}` === location.hash) ?? 'brew';

/** Shots without a backup before the app says something */
const REMIND = 20;

export interface Advised extends Diagnosis {
  /** The recipe the change starts from */
  from: Recipe;
  shotId: string;
  /** The last change, when it made things worse and is taken back */
  undo?: Lever;
}

/** Shot times as they would be without pre-infusion */
const plain = <T extends { time: number; pre?: number }>(s: T): T => ({ ...s, time: s.time - (s.pre ?? 0) });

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
  /** A recipe from a link, waiting for an answer */
  shared = $state<Shared | 'damaged' | null>(null);
  tab = $state<Tab>(tabFromHash());
  bean = $derived(this.beans.find((b) => b.id === this.settings.activeBeanId) ?? this.beans[0] ?? null);
  grinder = $derived(this.settings.grinders.find((g) => g.id === this.settings.grinderId) ?? this.settings.grinders[0]!);
  gear = $derived(this.#gear(this.grinder));

  #gear({ finer, grindStep }: Grinder): Gear {
    return { finer, grindStep, hasTemp: this.settings.hasTemp };
  }

  pre = $derived(this.settings.pre ?? 0);
  /** Grams of coffee for the next shot */
  dose = $derived(this.bean?.next.dose ?? this.settings.dose);
  freddoDose = $derived(this.settings.freddoDose ?? this.dose);
  freddo = $derived(this.settings.freddo ?? freddoYield(this.freddoDose));
  /** The recipe for the next freddo. Grind and temperature follow the espresso, plus what your freddos taught you. */
  freddoRecipe = $derived.by((): Recipe => {
    const { grind = null, temp = null } = this.bean?.next ?? {};
    return {
      dose: this.freddoDose, yield: this.freddo,
      grind: grind === null ? null : Math.max(0, round(grind + (this.bean?.freddoGrind?.[this.grinder.id] ?? 0), 0.01)),
      temp: temp === null ? null : temp + (this.bean?.freddoTemp ?? 0),
    };
  });
  unsaved = $derived(this.shots.filter((s) => s.at > (this.settings.backupAt ?? 0)).length);
  remind = $derived(this.stored && this.unsaved >= REMIND);

  #open() {
    if (!location.hash.startsWith('#r=')) return;
    this.shared = fromHash(location.hash) ?? 'damaged';
    history.replaceState(null, '', '#brew');
  }

  async load() {
    this.#open();
    try {
      const { beans, shots, settings } = await readAll();
      this.beans = beans.toSorted((a, b) => b.createdAt - a.createdAt);
      this.shots = shots.toSorted((a, b) => b.at - a.at);
      if (settings) this.settings = settings;
    } catch {
      this.stored = false;
    }
    addEventListener('hashchange', () => {
      this.#open();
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

  /** Shots to learn from. A freddo runs longer, which would make the grinder look faster than it is. */
  #shotsOn(bean: Bean, grinderId: string): Shot[] {
    return this.shotsOf(bean.id).filter((s) => !s.drink && (s.grinderId ?? FIRST_GRINDER) === grinderId).map(plain);
  }

  model(bean: Bean, grinder = this.grinder): GrindModel | null {
    return learnGrinder(this.#shotsOn(bean, grinder.id), bean.next.dose, this.#gear(grinder));
  }

  drift(bean: Bean): Drift | null {
    const best = bean.best?.grinderId === this.grinder.id ? plain(bean.best) : null;
    return findDrift(this.#shotsOn(bean, this.grinder.id), bean.next, this.gear, best, this.model(bean));
  }

  diagnose(shot: Shot): Advised | null {
    const bean = this.beans.find((b) => b.id === shot.beanId);
    if (!bean || !shot.taste) return null;
    const grinderId = shot.grinderId ?? FIRST_GRINDER;
    const grinder = this.settings.grinders.find((g) => g.id === grinderId) ?? this.grinder;
    // What helps an espresso says little about a longer shot, so a freddo starts fresh.
    const avoid = (shot.drink ? [] : this.#shotsOn(bean, grinderId))
      .filter((s) => s.at <= shot.at)
      .slice(0, 5)
      .flatMap(({ trial }) => (trial?.verdict === 'worse' ? [trial.lever] : []));
    const about = (s: Shot, taste: Taste) =>
      diagnose({
        ...plain(s),
        taste,
        roast: bean.roast,
        gear: this.#gear(grinder),
        daysOffRoast: daysOffRoast(bean.roastedOn, shot.at),
        unevenBefore: this.shots.find((p) => p.beanId === s.beanId && p.at < s.at)?.flags.some((f) => f !== 'drying') ?? false,
        model: s.drink ? null : this.model(bean, grinder),
        ...(s.drink && { target: freddoTarget(bean.roast, s.recipe.dose, s.recipe.yield) }),
        avoid,
      });
    const advice = about(shot, shot.taste);
    // It got worse: go back to where it was better, and turn something else from there.
    const { trial } = shot;
    const base = trial?.verdict === 'worse' && trial.lever !== 'prep' && advice.kind !== 'good' ? this.shots.find((s) => s.id === trial.from) : null;
    if (trial && base?.taste) return { ...about(base, base.taste), from: base.recipe, shotId: base.id, undo: trial.lever };
    return { ...advice, from: shot.recipe, shotId: shot.id };
  }

  /** Takes the advice, and remembers it so the next shot can tell whether it helped. */
  async follow(bean: Bean, { next, lever, shotId }: Advised) {
    const { trying: _, ...rest } = this.#latest(bean);
    const worthAsking = lever !== 'none' && lever !== 'water';
    await this.saveBean({ ...rest, next: { ...next }, ...(worthAsking && { trying: { shotId, lever, to: { ...next }, grinderId: this.grinder.id } }) });
  }

  /** Changes the next freddo and leaves the espresso alone. */
  async setFreddo(bean: Bean, { dose, yield: out, grind, temp }: Recipe) {
    const { freddoGrind, freddoTemp, ...rest } = this.#latest(bean);
    const { next } = rest;
    const grinds = { ...freddoGrind };
    if (grind !== null && next.grind !== null) grinds[this.grinder.id] = round(grind - next.grind, 0.01);
    const warmer = temp !== null && next.temp !== null ? temp - next.temp : freddoTemp;
    await this.saveBean({ ...rest, freddoGrind: grinds, ...(warmer && { freddoTemp: warmer }) });
    await this.saveSettings({ freddoDose: dose === this.dose ? undefined : dose, freddo: out === freddoYield(dose) ? undefined : out });
  }

  /** The change being tried, unless you have changed the recipe since */
  trying(bean: Bean): Bean['trying'] | null {
    const { trying, next } = bean;
    if (!trying || trying.grinderId !== this.grinder.id || !this.shots.some((s) => s.id === trying.shotId)) return null;
    return (Object.keys(next) as (keyof Recipe)[]).every((k) => next[k] === trying.to[k]) ? trying : null;
  }

  left(bean: Bean) {
    return coffeeLeft(bean, this.shots);
  }

  async addShared({ name, roast, recipe }: Shared) {
    const bean: Bean = {
      id: crypto.randomUUID(), name, roast, roastedOn: null, createdAt: Date.now(),
      next: { ...recipe, grind: null, temp: this.settings.hasTemp ? recipe.temp : null },
    };
    await this.saveBean(bean);
    await this.saveSettings({ activeBeanId: bean.id });
  }

  async saveSettings(change: Partial<Settings>) {
    Object.assign(this.settings, change);
    await this.#write(putSettings($state.snapshot(this.settings)));
  }

  saveUsual(change: Settings['usual']) {
    return this.saveSettings({ usual: { ...this.settings.usual, ...change } });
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
    await this.saveBean(shot ? { ...rest, best: { recipe: { ...shot.recipe }, time: shot.time, grinderId: shot.grinderId ?? FIRST_GRINDER, shotId: shot.id, ...(shot.pre && { pre: shot.pre }) } } : rest);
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
    // Only the first shot after a change can say whether it helped.
    const bean = this.beans.find((b) => b.id === shot.beanId);
    if (bean?.trying && shot.drink !== 'freddo') {
      const { trying: _, ...rest } = bean;
      await this.saveBean(rest);
    }
  }

  /** A shot you tasted later */
  async updateShot(shot: Shot) {
    this.shots = this.shots.map((s) => (s.id === shot.id ? shot : s));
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
    // Shots that came from a file are already in a backup.
    await this.saveSettings({ backupAt: Math.max(this.settings.backupAt ?? 0, ...shots.map((s) => s.at)) });
  }
}

export const app = new App();
