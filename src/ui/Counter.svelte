<script lang="ts">
  import type { Snippet } from 'svelte';
  import { i18n } from '../lib/i18n.svelte';

  interface Props {
    open: boolean;
    /** The recipe at a glance. Tap it to change it. */
    values: [label: string, text: string][];
    /** The first number turns into the second: coffee in, espresso out */
    flow?: boolean;
    children: Snippet;
  }
  let { open = $bindable(), values, flow = false, children }: Props = $props();
  const t = $derived(i18n.t);

  // Tap it, or pull it up and down like a drawer.
  let from = 0, pulled = false;
  function release(e: PointerEvent) {
    const way = e.clientY - from;
    pulled = Math.abs(way) > 24;
    if (pulled) open = way < 0;
  }
  function click(e: MouseEvent) {
    if (e.detail && pulled) return;
    open = !open;
  }
</script>

<button class={['values', { four: values.length > 3 }]} aria-expanded={open} aria-controls="counter" aria-label={open ? t.brew.closeRecipe : `${values.map(([label, text]) => `${label} ${text}`).join(', ')}. ${t.brew.openRecipe}`}
  onpointerdown={(e) => { from = e.clientY; pulled = false; e.currentTarget.setPointerCapture(e.pointerId); }} onpointerup={release} onclick={click}>
  <span class="grip"></span>
  {#if !open}
    <span class="row">
      {#each values as [label, text], i (label)}
        {#if flow && i === 1}<i aria-hidden="true">→</i>{/if}
        <span><b>{text}</b>{label}</span>
      {/each}
    </span>
  {/if}
</button>
<div class={['counter', { open }]} id="counter" inert={!open}><div>{@render children()}</div></div>

<style>
  .values { display: grid; gap: 0.35rem; margin-bottom: 0.6rem; padding: 0; border: 0; background: none; text-align: center; line-height: 1.35; touch-action: none; }
  .values[aria-expanded='true'] { min-height: 1.75rem; }
  .grip { place-self: center; width: 2.5rem; height: 0.3rem; border-radius: 1rem; background: color-mix(in oklab, var(--muted) 55%, transparent); }
  .values:hover .grip { background: var(--muted); }
  .row { display: grid; grid-auto-flow: column; justify-content: space-around; column-gap: 0.4rem; }
  .row > span { display: grid; white-space: nowrap; }
  b { unicode-bidi: plaintext; font-size: 1.6rem; font-weight: 600; letter-spacing: -0.03em; font-variant-numeric: tabular-nums; }
  i { margin-inline: -0.15rem; padding-top: 0.35rem; color: var(--accent); font-style: normal; font-weight: 700; }
  :global([dir='rtl']) i { transform: scaleX(-1); }
  .four .row > span { font-size: 0.92rem; }
  .four b { font-size: 1.4rem; }
  @media (max-width: 380px) {
    .four { margin-inline: -0.4rem; }
    .four .row { column-gap: 0.3rem; }
    .four .row > span { font-size: 0.85rem; }
    .four b { font-size: 1.2rem; }
  }
  .counter { display: grid; grid-template-rows: 0fr; opacity: 0; transition: grid-template-rows 0.45s cubic-bezier(0.3, 0, 0.1, 1), opacity 0.3s; }
  .counter.open { grid-template-rows: 1fr; opacity: 1; }
  .counter > div { overflow: hidden; min-height: 0; }
  .counter > div > :global(* + *) { border-top: 1px solid color-mix(in oklab, var(--ink) 16%, transparent); }
</style>
