<script lang="ts">
  import grains from '../../gl/grains.glsl?raw';
  import { paint } from '../../gl/gl';
  import shader from '../../gl/puck.frag?raw';
  import { i18n } from '../../lib/i18n.svelte';
  import Slider from './Slider.svelte';

  const t = $derived(i18n.t.guide);
  let uneven = $state(0.85);

  // Must match flow() in src/gl/puck.frag. The average is always 1, which is the point.
  const flow = (x: number) => 1 - 0.62 * uneven + uneven * 3.33 * [0.23, 0.58, 0.81].reduce((sum, c) => sum + Math.exp(-(((x - c) / 0.035) ** 2)), 0);
  const parts = $derived.by(() => {
    const n = 200;
    const flows = Array.from({ length: n }, (_, i) => flow((i + 0.5) / n));
    const sour = flows.filter((f) => f < 0.65).length / n;
    const bitter = flows.filter((f) => f > 1.6).length / n;
    return { sour, bitter, sweet: 1 - sour - bitter };
  });
  const verdict = $derived(parts.sour > 0.4 ? t.both : parts.bitter > 0.05 ? t.harsh : t.sweet);
</script>

<canvas {@attach paint(grains + shader, () => ({ uneven }))} aria-label="{t.puckAlt}. {verdict}"></canvas>
<Slider label={t.prep} from={t.even} to={t.clumpy} bind:value={uneven} text={verdict} />
<div class="bar" aria-hidden="true">
  <span class="sour" style="flex:{parts.sour}"></span><span class="sweet" style="flex:{parts.sweet}"></span><span class="bitter" style="flex:{parts.bitter}"></span>
</div>
<p class="read"><strong>{verdict}</strong><span>{t.puckShot}</span></p>

<style>
  canvas { display: block; width: 100%; height: 15rem; border-radius: var(--radius); }
  .bar { display: flex; height: 0.9rem; border-radius: 1rem; overflow: hidden; }
  .sour { background: #e3cc6b; }
  .sweet { background: #c27533; }
  .bitter { background: #26120a; }
</style>
