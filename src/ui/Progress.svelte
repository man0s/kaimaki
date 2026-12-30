<script lang="ts">
  import type { Shot } from '../core/types';
  import { tasteWords } from '../lib/describe';
  import { i18n } from '../lib/i18n.svelte';

  /** Tasted shots, newest first. Shows how sour and bitter settle down over time. */
  let { shots, day, onopen }: { shots: Shot[]; day: Intl.DateTimeFormat; onopen: (shot: Shot) => void } = $props();
  const t = $derived(i18n.t);
  const row = $derived(shots.slice(0, 12).toReversed());
  const good = (s: Shot) => Math.abs(s.taste!.balance) <= 0.2;
  let over = $state<Shot | null>(null);

  const x = (i: number) => ((i + 0.5) / row.length) * 100;
  const y = (s: Shot) => 50 - s.taste!.balance * 42;
</script>

<figure>
  <figcaption><h2>{t.progress.title}</h2><p>{t.progress.score(row.filter(good).length, row.length)}</p></figcaption>
  <div><span>{t.map.bitter}</span>
  <div class="plot">
    <div class="band"></div>
    <div class="shots">
      <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true"><polyline points={row.map((s, i) => `${x(i)},${y(s)}`).join(' ')} /></svg>
      {#each row as s, i (s.id)}
        <button style="left:{x(i)}%;width:{100 / row.length}%" aria-label="{day.format(s.at)}: {tasteWords(s.taste!)}"
          onclick={() => onopen(s)} onpointerenter={() => (over = s)} onpointerleave={() => (over = null)} onfocus={() => (over = s)} onblur={() => (over = null)}>
          <i class={{ latest: i === row.length - 1 }} style="top:{y(s)}%"></i>
        </button>
      {/each}
    </div>
  </div>
  <span>{t.map.sour}</span></div>
  <p class="muted" aria-hidden="true">{over ? `${day.format(over.at)}: ${tasteWords(over.taste!)}` : t.progress.hint}</p>
</figure>

<style>
  figure { display: grid; gap: 0.6rem; margin: 0; }
  .plot { position: relative; height: 11rem; border: 1px solid var(--line); border-radius: var(--radius); background: var(--surface); overflow: hidden; }
  .band { position: absolute; inset: 41.6% 0; background: color-mix(in oklab, var(--leaf) 18%, transparent); }
  span { font-size: 0.9rem; font-weight: 600; color: var(--muted); }
  .shots { position: absolute; inset: 0 0.4rem; }
  svg { position: absolute; width: 100%; height: 100%; }
  polyline { fill: none; stroke: var(--muted); stroke-width: 2; stroke-linejoin: round; vector-effect: non-scaling-stroke; opacity: 0.6; }
  button { position: absolute; inset-block: 0; translate: -50%; padding: 0; border: 0; background: none; }
  button:focus-visible { outline-offset: -3px; border-radius: 0.5rem; }
  i { position: absolute; left: 50%; width: 0.65rem; height: 0.65rem; translate: -50% -50%; border-radius: 50%; background: var(--muted); box-shadow: 0 0 0 2px var(--surface); transition: scale 0.2s; }
  i.latest { width: 0.95rem; height: 0.95rem; background: var(--accent); }
  button:hover i, button:focus-visible i { scale: 1.35; }
  figure > p { min-height: 1.45em; }
</style>
