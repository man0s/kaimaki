<script lang="ts">
  import { paint } from '../../gl/gl';
  import grains from '../../gl/grains.glsl?raw';
  import shader from '../../gl/grind.frag?raw';
  import { i18n } from '../../lib/i18n.svelte';
  import Slider from './Slider.svelte';

  const t = $derived(i18n.t.guide);
  let fine = $state(0.25);
  const seconds = $derived(Math.round(11 * Math.exp(fine * 1.75)));
  const verdict = $derived(seconds < 20 ? t.tooFast : seconds < 24 ? t.nearly : seconds <= 34 ? t.window : seconds <= 45 ? t.slow : t.clogged);
</script>

<canvas {@attach paint(grains + shader, () => ({ fine }))} aria-label="{t.grindAlt}. {verdict}"></canvas>
<Slider label={t.grind} from={t.coarse} to={t.fine} bind:value={fine} text="{verdict}, {t.about(seconds)}" />
<p class="read"><strong>{verdict}</strong><span>{t.about(seconds)}</span></p>

<style>
  canvas { display: block; width: 100%; height: 13rem; border-radius: var(--radius); }
</style>
