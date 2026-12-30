<script lang="ts">
  import { predictTime } from '../core/grinder';
  import type { Bean, Shot } from '../core/types';
  import { tasteWords } from '../lib/describe';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';
  import Advice from './Advice.svelte';
  import BeanForm from './BeanForm.svelte';
  import Sheet from './Sheet.svelte';
  import TasteMap from './TasteMap.svelte';

  const t = $derived(i18n.t);
  let editing = $state<Bean | 'new' | null>(null);
  let openShot = $state<Shot | null>(null);
  const bean = $derived(app.bean);
  const shots = $derived(bean ? app.shotsOf(bean.id) : []);
  const advice = $derived(openShot ? app.diagnose(openShot) : null);
  const day = $derived(new Intl.DateTimeFormat(i18n.lang === 'el' ? 'el' : undefined, { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }));

  const perStep = $derived.by(() => {
    const model = bean && app.model(bean);
    if (!model || !bean) return null;
    const { gear } = app.settings;
    const from = (model.range[0] + model.range[1]) / 2;
    const a = predictTime(model, from, bean.next.yield, gear);
    const b = predictTime(model, from + (gear.finer === 'lower' ? -1 : 1) * gear.grindStep, bean.next.yield, gear);
    return a && b ? b - a : null;
  });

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
  {#if !bean}
    <p class="muted">{t.beans.empty}</p>
  {:else}
    <div class="choice" role="radiogroup" aria-label={t.beans.title}>
      {#each app.beans as b (b.id)}
        <label class="pill"><input type="radio" name="bean" checked={b.id === bean.id} onchange={() => app.saveSettings({ activeBeanId: b.id })} />{b.name}</label>
      {/each}
    </div>
    {#if shots.some((s) => s.taste && !s.flags.includes('both'))}<TasteMap {shots} />{/if}
    {#if perStep}<p>{t.beans.perStep(perStep.toFixed(perStep < 3 ? 1 : 0))}</p>{/if}
    <div class="row head"><h2>{t.beans.shots}</h2><button class="btn plain" onclick={() => (editing = bean)}>{t.beans.edit}<span class="hidden"> {bean.name}</span></button></div>
    {#if !shots.length}
      <p class="muted">{t.beans.noShots} <a href="#brew">{t.beans.first}</a></p>
    {:else}
      <ul>
        {#each shots as s (s.id)}
          <li>
            <button onclick={() => (openShot = s)}>
              <strong>{t.beans.shot(s.recipe.dose, s.recipe.yield, s.time)}</strong>
              <span class="muted">{day.format(s.at)}{s.recipe.grind !== null ? t.beans.atGrind(s.recipe.grind) : ''}</span>
              <span>{s.flags.includes('both') ? t.flags.both : s.taste ? tasteWords(s.taste) : t.beans.notTasted}</span>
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
    {#if advice}<Advice diagnosis={advice} from={s.recipe} />{:else}<p>{t.beans.noAdvice}</p>{/if}
    <button class="btn primary" onclick={async () => { if (bean) await app.setNext(bean, s.recipe); openShot = null; location.hash = 'brew'; }}>{t.beans.again}</button>
    <button class="btn" onclick={() => (openShot = null)}>{t.close}</button>
    <button class="btn plain" onclick={() => removeShot(s)}>{t.beans.deleteShot}</button>
  </Sheet>
{/if}

<style>
  .head { justify-content: space-between; }
  .choice .pill { flex: 0 1 auto; border-radius: 99rem; }
  a { color: var(--accent); }
  ul { list-style: none; margin: 0; padding: 0; }
  li + li { border-top: 1px solid var(--line); }
  li button { display: grid; width: 100%; padding: 0.8rem 0; border: 0; background: none; text-align: left; font-variant-numeric: tabular-nums; }
</style>
