<script lang="ts">
  import { i18n } from '../../lib/i18n.svelte';
  import Slider from './Slider.svelte';

  const t = $derived(i18n.t.guide);
  let days = $state(4);
  const foam = $derived(0.08 + 0.55 * Math.exp(-days / 14));
  const grams = $derived(Math.round(30 * (1 - foam) + 30 * foam * 0.2));
  const TOP = 34, BOTTOM = 146;
  const line = $derived(TOP + (BOTTOM - TOP) * foam);
  const bubbles = Array.from({ length: 46 }, (_, i) => ({ x: 100 + ((i * 0.754878) % 1) * 120, y: (i * 0.56984) % 1, r: 1.5 + ((i * 7) % 5) * 0.7 }));
</script>

<svg viewBox="0 0 320 190" role="img" aria-label={t.glassAlt(grams)}>
  <defs>
    <clipPath id="glass"><path d="M96 20H224L212 140Q210 150 200 150H120Q110 150 108 140Z" /></clipPath>
    <linearGradient id="brew" x2="0" y2="1"><stop stop-color="#7a4020" /><stop offset="0.4" stop-color="#2e140a" /></linearGradient>
  </defs>
  <g clip-path="url(#glass)">
    <rect x="90" y={line} width="140" height="130" fill="url(#brew)" />
    <rect x="90" y={TOP} width="140" height={line - TOP} fill="#cf924c" />
    {#each bubbles as b (b)}<circle cx={b.x} cy={TOP + b.y * (line - TOP)} r={b.r} fill="#f0c48a" opacity="0.6" />{/each}
  </g>
  <path d="M96 20H224L212 140Q210 150 200 150H120Q110 150 108 140Z" fill="none" stroke="var(--muted)" stroke-width="3" />
  <path d="M226 {TOP}h18" stroke="var(--ink)" stroke-width="2" /><text x="250" y={TOP + 5}>30 ml</text>
  <rect x="70" y="154" width="180" height="30" rx="8" fill="var(--ink)" />
  <text class="scale" x="160" y="175" text-anchor="middle">{grams} g</text>
</svg>
<Slider label={t.days} from={t.fresh} to={t.old} min={2} max={40} step={1} bind:value={days} text="{t.after(days)}, {grams} g" />
<p class="read"><strong>{t.sameLine(grams)}</strong><span>{t.after(days)}</span></p>

<style>
  svg { display: block; width: 100%; border-radius: var(--radius); background: var(--surface); }
  text { font-size: 14px; font-weight: 650; fill: var(--ink); }
  .scale { font-size: 19px; font-weight: 750; fill: var(--bg); font-variant-numeric: tabular-nums; }
</style>
