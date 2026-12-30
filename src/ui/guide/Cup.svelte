<script lang="ts">
  import { createCup } from '../../gl/fluid';
  import { i18n } from '../../lib/i18n.svelte';

  const t = $derived(i18n.t.guide);

  let mode = $state<'stir' | 'milk'>('stir');
  let cup: ReturnType<typeof createCup> = null;
  let last: { x: number; y: number; t: number } | null = null;

  const attach = (canvas: HTMLCanvasElement) => {
    cup = createCup(canvas);
    return () => cup?.destroy();
  };
  const at = (e: PointerEvent & { currentTarget: HTMLElement }) => {
    const box = e.currentTarget.getBoundingClientRect();
    return { x: (e.clientX - box.left) / box.width, y: 1 - (e.clientY - box.top) / box.height, t: e.timeStamp };
  };
  function down(e: PointerEvent & { currentTarget: HTMLElement }) {
    e.currentTarget.setPointerCapture(e.pointerId);
    last = at(e);
    if (mode === 'milk') cup?.pourAt(last);
  }
  function move(e: PointerEvent & { currentTarget: HTMLElement }) {
    if (!last) return;
    const p = at(e);
    const dt = Math.max(0.008, (p.t - last.t) / 1000);
    const strength = mode === 'stir' ? 0.45 : 0.12;
    const limit = (v: number) => Math.max(-1.6, Math.min(1.6, v));
    cup?.push(p.x, p.y, limit(((p.x - last.x) / dt) * strength), limit(((p.y - last.y) / dt) * strength));
    if (mode === 'milk') cup?.pourAt(p);
    last = p;
  }
  function up() {
    last = null;
    cup?.pourAt(null);
  }
</script>

<div class="toy">
  <div class="saucer">
    <div class="handle"></div>
    <div class="rim">
      <canvas {@attach attach} onpointerdown={down} onpointermove={move} onpointerup={up} onpointercancel={up} aria-label={t.cup}></canvas>
    </div>
  </div>
  <div class="row">
    <div class="choice" role="radiogroup" aria-label={t.tool}>
      <label><input type="radio" bind:group={mode} value="stir" />{t.stir}</label>
      <label><input type="radio" bind:group={mode} value="milk" />{t.milk}</label>
    </div>
    <button class="btn plain" onclick={() => cup?.reset()}>{t.newCup}</button>
  </div>
</div>

<style>
  .toy { display: grid; gap: 1.25rem; justify-items: center; }
  .saucer { position: relative; width: min(100%, 21rem); aspect-ratio: 1; }
  .rim {
    position: absolute; inset: 0 8% 8% 0; padding: 4.2%; border-radius: 50%; background: linear-gradient(145deg, #fff, #d5dbdf);
    box-shadow: 0 1.2rem 2.4rem #0004, inset 0 0 0 1px #0001;
  }
  .handle { position: absolute; right: 1%; bottom: 9%; width: 34%; height: 12%; border-radius: 99rem; rotate: 42deg; background: linear-gradient(#fff, #c6cdd2); box-shadow: 0 0.8rem 1.4rem #0004; }
  canvas { display: block; width: 100%; aspect-ratio: 1; border-radius: 50%; touch-action: none; cursor: grab; background: radial-gradient(#cf924c 40%, #6b3a1b); }
  canvas:active { cursor: grabbing; }
  .row { justify-content: center; }
</style>
