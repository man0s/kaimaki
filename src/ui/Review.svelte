<script lang="ts">
  import { untrack } from 'svelte';
  import type { Diagnosis } from '../core/diagnose';
  import type { Bean, Flag, Shot, Taste } from '../core/types';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';
  import Advice from './Advice.svelte';
  import Sheet from './Sheet.svelte';
  import Stepper from './Stepper.svelte';
  import TasteMap from './TasteMap.svelte';

  let { bean, seconds, onclose }: { bean: Bean; seconds: number; onclose: () => void } = $props();
  const t = $derived(i18n.t);
  let time = $state(untrack(() => Math.round(seconds)));
  let inCup = $state(untrack(() => bean.next.yield));
  let taste = $state<Taste | null>(null);
  let flags = $state<Flag[]>([]);
  let result = $state<{ shot: Shot; diagnosis: Diagnosis } | null>(null);

  async function save() {
    const shot: Shot = {
      id: crypto.randomUUID(), beanId: bean.id, at: Date.now(), time, flags: [...flags], grinderId: app.grinder.id,
      recipe: { ...bean.next, yield: inCup },
      taste: taste ?? (flags.length ? { balance: 0, strength: 0 } : null),
    };
    await app.addShot(shot);
    const diagnosis = app.diagnose(shot);
    if (diagnosis) result = { shot, diagnosis };
    else onclose();
  }

  async function use() {
    const { shot, diagnosis } = result!;
    await app.setNext(bean, diagnosis.next);
    if (diagnosis.kind === 'good') await app.setBest(bean, shot);
    onclose();
  }
</script>

<Sheet label={t.review.label} {onclose}>
  {#if result}
    <Advice diagnosis={result.diagnosis} from={result.shot.recipe} />
    <button class="btn primary" onclick={use}>{result.diagnosis.kind === 'good' ? t.beans.saveBest : t.review.use}</button>
    <button class="btn plain" onclick={onclose}>{result.diagnosis.kind === 'good' ? t.close : t.review.keep}</button>
  {:else}
    <h1>{t.review.title}</h1>
    <p class="muted">{t.review.hint}</p>
    <TasteMap value={taste} onchange={(v) => (taste = v)} />
    <details><summary>{t.review.unsure}</summary><p>{t.review.tell}</p></details>
    <div class="choice" role="group" aria-label={t.review.more}>
      {#each Object.entries(t.flags) as [flag, text] (flag)}
        <label><input type="checkbox" value={flag} bind:group={flags} />{text}</label>
      {/each}
    </div>
    <div class="pair">
      <Stepper label={t.time} value={time} step={1} min={1} max={180} unit="s" onchange={(v) => (time = v)} />
      <Stepper label={t.inCup} value={inCup} step={0.5} min={1} max={200} unit="g" onchange={(v) => (inCup = v)} />
    </div>
    <button class="btn primary" onclick={save}>{taste || flags.length ? t.review.advise : t.review.save}</button>
    <button class="btn plain" onclick={onclose}>{t.review.discard}</button>
  {/if}
</Sheet>

<style>
  details { text-align: center; }
  summary { display: inline-grid; place-items: center; min-height: 2.75rem; font-weight: 650; color: var(--accent); cursor: pointer; list-style: none; }
  summary::-webkit-details-marker { display: none; }
  .pair { display: grid; grid-template-columns: 1fr 1fr; gap: 1px; background: var(--line); border: 1px solid var(--line); border-radius: var(--radius); overflow: hidden; }
</style>
