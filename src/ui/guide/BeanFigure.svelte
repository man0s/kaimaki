<script lang="ts">
  import { ROASTS } from '../../core/roast';
  import shader from '../../gl/bean.frag?raw';
  import { calm, paint } from '../../gl/gl';
  import { i18n } from '../../lib/i18n.svelte';
  import Slider from './Slider.svelte';

  const t = $derived(i18n.t.guide);
  let roast = $state(0.5);
  const name = $derived(roast < 0.34 ? 'light' : roast < 0.67 ? 'medium' : 'dark');
  const r = $derived(ROASTS[name]);

  let yaw = -0.5, pitch = 0.5, spin = 0.35, held = false;
  const draw = paint(shader, (dt) => {
    if (!held) {
      yaw += spin * dt;
      spin += ((calm.matches ? 0 : 0.35) - spin) * (1 - Math.exp(-1.2 * dt));
    }
    return { roast, turn: [yaw, pitch] };
  });
  function drag(e: PointerEvent) {
    if (!held) return;
    yaw -= e.movementX * 0.012;
    pitch = Math.max(-1.4, Math.min(1.4, pitch - e.movementY * 0.012));
    spin = -e.movementX * 0.5;
  }
</script>

<canvas {@attach draw} aria-label="{t.beanAlt}. {i18n.t.roasted[name]}"
  onpointerdown={(e) => { held = true; e.currentTarget.setPointerCapture(e.pointerId); }}
  onpointermove={drag} onpointerup={() => (held = false)} onpointercancel={() => (held = false)}></canvas>
<Slider label={t.roast} from={i18n.t.roast.light} to={i18n.t.roast.dark} bind:value={roast} text={i18n.t.roasted[name]} />
<p class="read"><strong>{i18n.t.roasted[name]}</strong></p>
<dl>
  <div><dt>{t.ratio}</dt><dd>1 : {r.ratio[1]}</dd></div>
  <div><dt>{i18n.t.time}</dt><dd>{r.time[0]}–{r.time[1]} s</dd></div>
  <div><dt>{i18n.t.water}</dt><dd>{r.temp[1]} °C</dd></div>
  <div><dt>{t.bestAge}</dt><dd>{t.daysRange(...r.rest)}</dd></div>
</dl>

<style>
  canvas { display: block; width: 100%; height: 16rem; touch-action: pan-y; cursor: grab; }
  canvas:active { cursor: grabbing; }
  dl { display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem 1.5rem; margin: 0; }
  dl div { display: flex; justify-content: space-between; border-bottom: 1px solid var(--line); padding-bottom: 0.4rem; }
  dt { color: var(--muted); }
  dd { margin: 0; font-weight: 700; font-variant-numeric: tabular-nums; }
</style>
