<script lang="ts">
  import { untrack } from 'svelte';
  import type { Bean, Flag, Recipe, Shot, Taste, Verdict } from '../core/types';
  import { i18n } from '../lib/i18n.svelte';
  import { app, type Advised } from '../lib/store.svelte';
  import Advice from './Advice.svelte';
  import Sheet from './Sheet.svelte';
  import Stepper from './Stepper.svelte';
  import TasteMap from './TasteMap.svelte';

  interface Props {
    bean: Bean;
    seconds: number;
    /** What was brewed, when not the next espresso */
    recipe?: Recipe;
    drink?: Shot['drink'];
    /** Already in the journal, but not tasted yet */
    saved?: Shot | null;
    onclose: () => void;
  }
  let { bean, seconds, recipe = bean.next, drink, saved = null, onclose }: Props = $props();
  const t = $derived(i18n.t);
  let time = $state(untrack(() => Math.round(seconds)));
  let inCup = $state(untrack(() => recipe.yield));
  let taste = $state<Taste | null>(null);
  let flags = $state<Flag[]>([]);
  /** What you changed after the last shot, if this one can tell whether it helped */
  const trying = untrack(() => (drink || saved ? null : app.trying(bean)));
  let verdict = $state<Verdict | null>(null);
  let result = $state<{ shot: Shot; diagnosis: Advised } | null>(null);

  async function save() {
    const shot: Shot = {
      ...(saved ?? { id: crypto.randomUUID(), beanId: bean.id, at: Date.now(), grinderId: app.grinder.id, ...(app.pre && { pre: app.pre }), ...(drink && { drink }) }),
      time, flags: [...flags],
      ...(trying && verdict && { trial: { lever: trying.lever, from: trying.shotId, verdict } }),
      recipe: { ...recipe, yield: inCup },
      taste: taste ?? (flags.length ? { balance: 0, strength: 0 } : null),
    };
    await (saved ? app.updateShot(shot) : app.addShot(shot));
    const diagnosis = app.diagnose(shot);
    if (diagnosis) result = { shot, diagnosis };
    else onclose();
  }

  async function use() {
    const { shot, diagnosis } = result!;
    if (drink) await app.setFreddo(bean, diagnosis.next);
    else await app.follow(bean, diagnosis);
    if (!drink && diagnosis.kind === 'good') await app.setBest(bean, shot);
    onclose();
  }
</script>

<Sheet label={t.review.label} {onclose}>
  {#if result}
    <Advice diagnosis={result.diagnosis} />
    <button class="btn primary" onclick={use}>{!drink && result.diagnosis.kind === 'good' ? t.beans.saveBest : t.review.use}</button>
    <button class="btn plain" onclick={onclose}>{result.diagnosis.kind === 'good' ? t.close : t.review.keep}</button>
  {:else}
    <h1>{t.review.title}</h1>
    {#if !drink}<p class="muted">{t.review.hint}</p>{/if}
    <TasteMap value={taste} onchange={(v) => (taste = v)} />
    <details><summary>{t.review.unsure}</summary><p>{t.review.tell}</p></details>
    <div class="choice" role="group" aria-label={t.review.more}>
      {#each Object.entries(t.flags) as [flag, text] (flag)}
        <label><input type="checkbox" value={flag} bind:group={flags} />{text}</label>
      {/each}
    </div>
    {#if trying}
      <fieldset class="choice">
        <legend>{t.levers[trying.lever]}: {t.review.helped}</legend>
        {#each ['better', 'same', 'worse'] as const as v (v)}<label><input type="radio" name="verdict" value={v} bind:group={verdict} />{t.review[v]}</label>{/each}
      </fieldset>
    {/if}
    <div class="pair">
      <Stepper label={t.time} value={time} step={1} min={1} max={180} unit="s" onchange={(v) => (time = v)} />
      <Stepper label={drink ? t.espressoOut : t.inCup} value={inCup} step={0.5} min={1} max={200} unit="g" onchange={(v) => (inCup = v)} />
    </div>
    <button class="btn primary" onclick={save}>{taste || flags.length ? t.review.advise : t.review.save}</button>
    <button class="btn plain" onclick={onclose}>{saved ? t.close : t.review.discard}</button>
  {/if}
</Sheet>

<style>
  details { text-align: center; }
  summary { display: inline-grid; place-items: center; min-height: 2.75rem; font-weight: 650; color: var(--accent); cursor: pointer; list-style: none; }
  summary::-webkit-details-marker { display: none; }
  .pair { display: grid; grid-template-columns: 1fr 1fr; gap: 1px; background: var(--line); border: 1px solid var(--line); border-radius: var(--radius); overflow: hidden; }
</style>
