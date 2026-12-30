<script lang="ts">
  import { round } from '../core/roast';
  import { i18n } from '../lib/i18n.svelte';

  interface Props {
    /** Grams of coffee */
    coffee: number;
    /** What is in the cup now */
    out: number;
    unit: 'g' | 'ml';
    ratio: { from: number; to: number };
    /** Goes back to the usual amount. Left out when it is already there. */
    onreset?: (() => void) | undefined;
  }
  let { coffee, out, unit, ratio, onreset }: Props = $props();
  const from = $derived(Math.round(coffee * ratio.from)), to = $derived(Math.round(coffee * ratio.to));
</script>

<button class={{ off: out < from || out > to }} disabled={!onreset} onclick={onreset}>
  {i18n.t.freddo.recommended}: <bdi>{round(coffee, 0.1)} g × {ratio.from}–{ratio.to} = {from}–{to} {unit}</bdi>
</button>

<style>
  button { width: 100%; min-height: 1.75rem; padding: 0 0 0.35rem; border: 0; background: none; color: var(--muted); font-size: 0.92rem; font-weight: 600; text-align: center; font-variant-numeric: tabular-nums; }
  bdi { direction: ltr; white-space: nowrap; }
  button:not(:disabled) { cursor: pointer; text-decoration: underline dotted; text-underline-offset: 0.25em; }
  .off { color: var(--accent); }
</style>
