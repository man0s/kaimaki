<script lang="ts">
  import { change } from '../lib/describe';
  import { i18n } from '../lib/i18n.svelte';
  import type { Advised } from '../lib/store.svelte';
  import Basket from './tips/Basket.svelte';
  import Compare from './tips/Compare.svelte';

  let { diagnosis }: { diagnosis: Advised } = $props();
  const t = $derived(i18n.t);
  const from = $derived(diagnosis.from);
  const delta = $derived(change(from, diagnosis.next));
</script>

<div class="stack">
  {#if diagnosis.undo}<p><b>{t.levers[diagnosis.undo]}</b>: {t.review.undo(t.share.recipe(from.dose, from.yield, null) + (from.grind === null ? '' : t.beans.atGrind(from.grind)))}</p>{/if}
  <h2 class={{ good: diagnosis.kind === 'good' }}>{t.levers[diagnosis.lever]}</h2>
  {#if delta}
    <p class="delta">
      <span>{delta.label}</span>
      <s><span class="hidden">{t.from} </span>{delta.from}</s>
      <svg viewBox="0 0 24 12" width="24" aria-hidden="true"><path d="M0 6h21M16 1l5 5-5 5" fill="none" stroke="currentColor" stroke-width="2" /></svg>
      <strong><span class="hidden">{t.to} </span>{delta.to}</strong>
    </p>
  {/if}
  {#if diagnosis.lever === 'prep'}<Basket />{:else}<Compare lever={diagnosis.lever} {from} to={diagnosis.next} />{/if}
  <p>{t.why[diagnosis.why]}</p>
  {#if diagnosis.notes.length}
    <ul class="muted">
      {#each diagnosis.notes as note (note)}<li>{t.notes[note]}</li>{/each}
    </ul>
  {/if}
</div>

<style>
  h2 { font-size: 1.75rem; color: var(--accent); }
  h2.good { color: var(--leaf); }
  .delta { display: flex; align-items: baseline; flex-wrap: wrap; gap: 0.6rem; font-variant-numeric: tabular-nums; }
  .delta > span { color: var(--muted); font-weight: 600; }
  .delta s { font-size: 1.25rem; color: var(--muted); }
  .delta strong { font-size: 2rem; line-height: 1; }
  ul { margin: 0; padding-inline-start: 1.1rem; display: grid; gap: 0.4rem; }
</style>
