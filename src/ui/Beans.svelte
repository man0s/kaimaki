<script lang="ts">
  import { FIRST_GRINDER, predictTime } from '../core/grinder';
  import type { Bean, Recipe, Shot } from '../core/types';
  import { tasteWords } from '../lib/describe';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';
  import Advice from './Advice.svelte';
  import BeanForm from './BeanForm.svelte';
  import { saveBackup } from '../lib/save';
  import type { Shared } from '../lib/share';
  import Progress from './Progress.svelte';
  import Review from './Review.svelte';
  import Share from './Share.svelte';
  import Sheet from './Sheet.svelte';
  import TasteMap from './TasteMap.svelte';

  const t = $derived(i18n.t);
  let editing = $state<Bean | 'new' | null>(null);
  let openShot = $state<Shot | null>(null);
  let rating = $state<Shot | null>(null);
  const bean = $derived(app.bean);
  let sharing = $state<Shared | null>(null);
  const shots = $derived(bean ? app.shotsOf(bean.id) : []);
  const left = $derived(bean ? app.left(bean) : null);
  const tasted = $derived(shots.filter((s) => s.taste && !s.flags.includes('both')));
  const advice = $derived(openShot ? app.diagnose(openShot) : null);
  const day = $derived(new Intl.DateTimeFormat(i18n.lang === 'en' ? undefined : i18n.lang, { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }));

  const perStep = $derived.by(() => {
    const model = bean && app.model(bean);
    if (!model || !bean) return null;
    const { gear } = app;
    const from = (model.range[0] + model.range[1]) / 2;
    const a = predictTime(model, from, bean.next.yield, gear);
    const b = predictTime(model, from + (gear.finer === 'lower' ? -1 : 1) * gear.grindStep, bean.next.yield, gear);
    return a && b ? b - a : null;
  });

  function share(recipe: Recipe, time: number | null) {
    if (bean) sharing = { name: bean.name, roast: bean.roast, recipe: { ...recipe }, time, grinder: app.grinder.name };
    openShot = null;
  }
  // With several grinders, a number needs the name of the grinder next to it.
  function at(grind: number, grinderId = FIRST_GRINDER) {
    const i = app.settings.grinders.findIndex((g) => g.id === grinderId);
    return t.beans.atGrind(grind) + (app.settings.grinders.length > 1 && i >= 0 ? ` (${app.settings.grinders[i]!.name || t.setup.nth(i + 1)})` : '');
  }
  async function again(recipe: Recipe, grinderId = FIRST_GRINDER, drink?: Shot['drink']) {
    if (bean && drink) {
      if (app.settings.grinders.some((g) => g.id === grinderId)) await app.useGrinder(grinderId);
      await app.setFreddo(app.bean!, { ...recipe, grind: grinderId === app.grinder.id ? recipe.grind : null });
    } else if (bean) await app.brewAgain(bean, recipe, grinderId);
    openShot = null;
    location.hash = drink ?? 'brew';
  }
  function removeBean(b: Bean) {
    const count = app.shotsOf(b.id).length;
    if (!confirm(t.beans.confirmBeans(b.name, count))) return;
    editing = null;
    void app.removeBean(b.id);
  }
  function removeShot(s: Shot) {
    if (!confirm(t.beans.confirmShot)) return;
    openShot = null;
    void app.removeShot(s.id);
  }
</script>

<div class="stack">
  <div class="row head"><h1>{t.beans.title}</h1><button class="btn" onclick={() => (editing = 'new')}>{t.beans.add}</button></div>
  {#if app.remind}
    <div class="card">
      <p>{t.backup.remind(app.unsaved)}</p>
      <div class="row"><button class="btn primary" onclick={saveBackup}>{t.setup.backup}</button><button class="btn plain" onclick={() => app.saveSettings({ backupAt: Date.now() })}>{t.backup.later}</button></div>
    </div>
  {/if}
  {#if !bean}
    <p class="muted">{t.beans.empty}</p>
  {:else}
    <div class="choice" role="radiogroup" aria-label={t.beans.title}>
      {#each app.beans as b (b.id)}
        <label class="pill"><input type="radio" name="bean" checked={b.id === bean.id} onchange={() => app.saveSettings({ activeBeanId: b.id })} />{b.name}</label>
      {/each}
    </div>
    {#if left}<p>{left.shots > 0 ? t.beans.left(left.shots, left.grams) : t.beans.empties}</p>{/if}
    {#if tasted.length}<TasteMap {shots} />{/if}
    {#if tasted.length >= 3}<Progress shots={tasted} {day} onopen={(s) => (openShot = s)} />{/if}
    {#if perStep}<p>{t.beans.perStep(perStep.toFixed(perStep < 3 ? 1 : 0))}</p>{/if}
    {#if bean.best}
      {const best = $derived(bean.best)}
      <div class="best">
        <h2>{t.beans.best}</h2>
        <p>{t.beans.shot(best.recipe.dose, best.recipe.yield, best.time)}{best.recipe.grind !== null ? at(best.recipe.grind, best.grinderId) : ''}</p>
        <button class="btn" onclick={() => again(best.recipe, best.grinderId)}>{t.beans.brewBest}</button>
      </div>
      <button class="btn" onclick={() => share(best.recipe, best.time)}>{t.share.title}</button>
    {/if}
    <div class="row head"><h2>{t.beans.shots}</h2><button class="btn plain" onclick={() => (editing = bean)}>{t.beans.edit}<span class="hidden"> {bean.name}</span></button></div>
    {#if !shots.length}
      <p class="muted">{t.beans.noShots} <a href="#brew">{t.beans.first}</a></p>
    {:else}
      <ul>
        {#each shots as s (s.id)}
          <li>
            <button onclick={() => (openShot = s)}>
              <strong>{t.beans.shot(s.recipe.dose, s.recipe.yield, s.time)}{s.drink ? `, ${t.drinks[s.drink]}` : ''}</strong>
              <span class="muted">{day.format(s.at)}{s.recipe.grind !== null ? at(s.recipe.grind, s.grinderId) : ''}</span>
              <span>{s.flags.includes('both') ? t.flags.both : s.taste ? tasteWords(s.taste) : t.beans.notTasted}{#if s.id === bean.best?.shotId}<b class="mark">{t.beans.best}</b>{/if}</span>
            </button>
          </li>
        {/each}
      </ul>
    {/if}
  {/if}
</div>

{#if editing}
  <Sheet label={t.beans.title} onclose={() => (editing = null)}>
    <h1>{editing === 'new' ? t.beans.newTitle : t.beans.editTitle}</h1>
    <BeanForm bean={editing === 'new' ? null : editing} ondone={() => (editing = null)} />
    <button class="btn plain" onclick={() => (editing = null)}>{t.cancel}</button>
    {#if editing !== 'new'}<button class="btn plain" onclick={() => editing && editing !== 'new' && removeBean(editing)}>{t.beans.deleteBeans}</button>{/if}
  </Sheet>
{/if}
{#if openShot}
  {const s = $derived(openShot)}
  <Sheet label={t.beans.shots} onclose={() => (openShot = null)}>
    <p class="muted">{day.format(s.at)}: {t.beans.shot(s.recipe.dose, s.recipe.yield, s.time)}</p>
    {#if advice}<Advice diagnosis={advice} />{:else}<p>{t.beans.noAdvice}</p>{/if}
    {#if !s.taste}<button class="btn primary" onclick={() => { rating = s; openShot = null; }}>{t.review.title}</button>{/if}
    <button class={['btn', { primary: s.taste }]} onclick={() => again(s.recipe, s.grinderId, s.drink)}>{t.beans.again}</button>
    {#if bean && !s.drink}
      {const isBest = $derived(s.id === bean.best?.shotId)}
      <button class="btn" onclick={() => { void app.setBest(bean, isBest ? null : s); openShot = null; }}>{isBest ? t.beans.forgetBest : t.beans.saveBest}</button>
    {/if}
    <button class="btn" onclick={() => share(s.recipe, s.time)}>{t.share.title}</button>
    <button class="btn plain" onclick={() => (openShot = null)}>{t.close}</button>
    <button class="btn plain" onclick={() => removeShot(s)}>{t.beans.deleteShot}</button>
  </Sheet>
{/if}

{#if rating && bean}<Review {bean} seconds={rating.time} recipe={rating.recipe} drink={rating.drink} saved={rating} onclose={() => (rating = null)} />{/if}
{#if sharing}<Share shared={sharing} onclose={() => (sharing = null)} />{/if}

<style>
  .card { display: grid; gap: 0.75rem; padding: 1rem 1.1rem; border: 1px solid var(--line); border-radius: var(--radius); background: var(--surface); }
  .head { justify-content: space-between; }
  .choice .pill { flex: 0 1 auto; border-radius: 99rem; }
  .best { display: grid; grid-template-columns: 1fr auto; align-items: center; gap: 0 0.75rem; padding: 0.9rem 1.1rem; border: 1px solid var(--line); border-radius: var(--radius); background: var(--surface); }
  .best h2 { font-size: 1.05rem; color: var(--leaf); }
  .best p { grid-row: 2; font-variant-numeric: tabular-nums; }
  .best .btn { grid-area: 1 / 2 / 3; }
  .mark { margin-inline-start: 0.5rem; color: var(--leaf); }
  a { color: var(--accent); }
  ul { list-style: none; margin: 0; padding: 0; }
  li + li { border-top: 1px solid var(--line); }
  li button { display: grid; width: 100%; padding: 0.8rem 0; border: 0; background: none; text-align: start; font-variant-numeric: tabular-nums; }
</style>
