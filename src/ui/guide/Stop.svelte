<script lang="ts">
  import { i18n } from '../../lib/i18n.svelte';
  import Slider from './Slider.svelte';

  const t = $derived(i18n.t.guide);
  let stop = $state(48);
  const W = 320, H = 150, MAX = 60;
  const curves = $derived([
    { name: i18n.t.map.sour, color: '#d9b92e', f: (g: number) => Math.exp(-g / 13), at: 5 },
    { name: t.sweetness, color: '#d07a30', f: (g: number) => 0.85 * Math.exp(-(((g - 21) / 14) ** 2)), at: 21 },
    { name: i18n.t.map.bitter, color: '#b8623c', f: (g: number) => 0.8 * (1 - Math.exp(-((g / 42) ** 3))), at: 52 },
  ]);
  const x = (g: number) => (g / MAX) * W;
  const y = (v: number) => H - 6 - v * (H - 30);
  const path = (f: (g: number) => number) => Array.from({ length: 61 }, (_, g) => `${g ? 'L' : 'M'}${x(g).toFixed(1)} ${y(f(g)).toFixed(1)}`).join('');
  const verdict = $derived(stop < 27 ? t.sourHeavy : stop <= 41 ? t.balanced : t.thinBitter);
</script>

<svg viewBox="0 0 {W} {H}" role="img" aria-label="{t.stopAlt}. {verdict}">
  <defs><clipPath id="poured"><rect width={x(stop)} height={H} style="transition:none" /></clipPath></defs>
  {#each curves as c (c.name)}
    <path d={path(c.f)} fill="none" stroke={c.color} stroke-width="2" opacity="0.35" />
    <g clip-path="url(#poured)">
      <path d="{path(c.f)}L{W} {H}L0 {H}Z" fill={c.color} opacity="0.3" />
      <path d={path(c.f)} fill="none" stroke={c.color} stroke-width="4" />
    </g>
    <text x={x(c.at)} y={y(c.f(c.at)) - 9} text-anchor={c.at < 10 ? 'start' : 'middle'}>{c.name}</text>
  {/each}
  <line x1={x(stop)} x2={x(stop)} y1="0" y2={H} stroke="var(--accent)" stroke-width="3" />
</svg>
<Slider label={t.stopAt} from="0 g" to="60 g" min={5} max={60} step={1} bind:value={stop} text="{stop} g, {verdict}" />
<p class="read"><strong>{verdict}</strong><span>{t.stopped(stop)}</span></p>

<style>
  svg { display: block; width: 100%; border-radius: var(--radius); background: var(--surface); }
  text { font-size: 13px; font-weight: 650; fill: var(--ink); }
</style>
