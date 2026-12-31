<script lang="ts">
  import type { Snippet } from 'svelte';
  import { i18n } from '../lib/i18n.svelte';

  interface Props {
    open: boolean;
    /** The recipe at a glance. Tap it to change it. */
    values: [label: string, text: string][];
    children: Snippet;
  }
  let { open = $bindable(), values, children }: Props = $props();
  const t = $derived(i18n.t);
</script>

<button class={['values', { four: values.length > 3 }]} aria-expanded={open} aria-controls="counter" aria-label={open ? t.brew.closeRecipe : t.brew.openRecipe} onclick={() => (open = !open)}>
  {#if open}<span class="grip"></span>
  {:else}{#each values as [label, text] (label)}<span><b>{text}</b>{label}</span>{/each}{/if}
</button>
<div class={['counter', { open }]} id="counter" inert={!open}><div>{@render children()}</div></div>

<style>
  .values { display: grid; grid-auto-flow: column; grid-auto-columns: 1fr; min-height: 1.75rem; margin-bottom: 0.6rem; padding: 0; border: 0; background: none; text-align: center; line-height: 1.35; }
  .values > span:not(.grip) { display: grid; padding-block: 0.35rem; }
  b { white-space: nowrap; unicode-bidi: plaintext; font-size: 1.6rem; font-weight: 600; letter-spacing: -0.03em; font-variant-numeric: tabular-nums; }
  .four { grid-auto-columns: auto; justify-content: space-around; column-gap: 0.5rem; }
  .four[aria-expanded='true'] { justify-content: center; }
  .four > span { white-space: nowrap; font-size: 0.95rem; }
  .four b { font-size: 1.4rem; }
  .grip { place-self: center; width: 3rem; height: 0.3rem; border-radius: 1rem; background: var(--muted); }
  .counter { display: grid; grid-template-rows: 0fr; opacity: 0; transition: grid-template-rows 0.45s cubic-bezier(0.3, 0, 0.1, 1), opacity 0.3s; }
  .counter.open { grid-template-rows: 1fr; opacity: 1; }
  .counter > div { overflow: hidden; min-height: 0; }
  .counter > div > :global(* + *) { border-top: 1px solid color-mix(in oklab, var(--ink) 16%, transparent); }
</style>
