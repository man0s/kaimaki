<script lang="ts">
  import type { Lever } from '../../core/diagnose';
  import type { Recipe } from '../../core/types';
  import { bar, Slosh } from '../../gl/bar';
  import basket from '../../gl/basket.frag?raw';
  import glass from '../../gl/glass.frag?raw';
  import portafilter from '../../gl/portafilter.glsl?raw';
  import room from '../../gl/room.glsl?raw';
  import { calm, paint } from '../../gl/gl';
  import grains from '../../gl/grains.glsl?raw';
  import { change } from '../../lib/describe';
  import { i18n } from '../../lib/i18n.svelte';
  import Slider from '../guide/Slider.svelte';

  let { lever, from, to }: { lever: Lever; from: Recipe; to: Recipe } = $props();
  const t = $derived(i18n.t.tips);
  const grind = $derived(lever === 'finer' || lever === 'coarser');
  const compares = $derived(lever !== 'none' && lever !== 'water');
  const delta = $derived(change(from, to));

  let at = $state(0);
  let shown = 0;
  let touched = false;
  let age = 0;
  let yaw = 0, spin = 0.25, held = false;
  const slosh = new Slosh();
  const mix = (a: number, b: number, part: number) => a + (b - a) * part;

  // Shows this shot first, then slides to the next one by itself, unless you got there before it.
  function follow(dt: number) {
    age += dt;
    if (!touched && age > 0.9 && at < 1) at = calm.matches ? 1 : Math.min(1, at + dt / 1.1);
    shown += (at - shown) * (1 - Math.exp(-9 * dt));
  }
  const drawBasket = paint(grains + basket, (dt) => {
    follow(dt);
    if (!held) {
      yaw += spin * dt;
      spin += ((calm.matches ? 0 : 0.12) - spin) * (1 - Math.exp(-1.5 * dt));
    }
    return { view: [yaw, 0.8], tool: [0, 0], needle: 0, press: 0, fine: mix(0.42, lever === 'finer' ? 0.95 : 0, shown), clumps: new Array(36).fill(0) };
  }, 0.8);
  const drawGlass = paint(room + portafilter + glass, (dt) => {
    follow(dt);
    if (!held) spin *= Math.exp(-2 * dt);
    yaw += spin * dt;
    const most = Math.max(from.yield, to.yield);
    // Larger than the real difference, or a few grams would be hard to see.
    const height = (g: number) => Math.max(-0.45, 0.16 - 1.7 * (1 - g / most));
    const moves = from.yield !== to.yield;
    const heat = lever === 'hotter' ? mix(0.3, 1, shown) : lever === 'cooler' ? mix(1, 0.3, shown) : lever === 'water' ? 0 : 0.5;
    return { level: height(mix(from.yield, to.yield, shown)), mark: moves ? height(to.yield) : -2, tilt: slosh.step(dt), heat, clear: lever === 'water' ? 1 : 0, tint: [0.5, 0.12, 0.08], spin: yaw, pour: 0, blond: 0.6, zoom: 1.05, lift: 0.02, shift: 0, view: 0.325, ...bar() };
  });
  function drag(e: PointerEvent) {
    if (!held) return;
    if (grind) {
      yaw -= e.movementX * 0.01;
      spin = -e.movementX * 0.4;
    } else {
      slosh.push(e.movementX, e.movementY);
      spin = Math.max(-2, Math.min(2, e.movementX * 0.12));
    }
  }
</script>

<div class="scene">
  <canvas {@attach grind ? drawBasket : drawGlass} aria-label={grind ? t.grounds : lever === 'water' ? t.waterGlass : t.espressoGlass}
    onpointerdown={(e) => { held = true; e.currentTarget.setPointerCapture(e.pointerId); }}
    onpointermove={drag} onpointerup={() => (held = false)} onpointercancel={() => (held = false)}></canvas>
  {#if compares}
    <div onpointerdown={() => (touched = true)} onkeydown={() => (touched = true)} role="presentation">
      <Slider label={t.compare} from="{t.thisShot}{delta ? `: ${delta.from}` : ''}" to="{t.nextShot}{delta ? `: ${delta.to}` : ''}" bind:value={at} text={at < 0.5 ? t.thisShot : t.nextShot} />
    </div>
  {/if}
</div>

<style>
  .scene { display: grid; gap: 0.25rem; }
  canvas { display: block; width: 100%; height: 18rem; border-radius: var(--radius); touch-action: pan-y; cursor: grab; }
  canvas:active { cursor: grabbing; }
</style>
