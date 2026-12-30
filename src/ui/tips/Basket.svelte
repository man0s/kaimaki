<script lang="ts">
  import shader from '../../gl/basket.frag?raw';
  import { calm, paint } from '../../gl/gl';
  import grains from '../../gl/grains.glsl?raw';
  import { i18n } from '../../lib/i18n.svelte';

  const t = $derived(i18n.t.tips);
  const PITCH = 0.95;
  const COUNT = 12;
  const scatter = () =>
    Array.from({ length: COUNT }, (_, i) => {
      const a = i * 2.4 + Math.random();
      const r = 0.8 * Math.sqrt((i + 0.5) / COUNT);
      return { x: r * Math.cos(a), z: r * Math.sin(a), size: 0.16 + Math.random() * 0.16 };
    });

  let clumps = scatter();
  let left = $state(COUNT);
  let stage = $state<'stir' | 'tamping' | 'done'>('stir');
  let tool = { x: 0, z: 0 };
  let goal = { x: 0, z: 0 };
  let holding = false;
  let needle = 0.35;
  let press = 0;

  const draw = paint(grains + shader, (dt) => {
    const ease = 1 - Math.exp(-14 * dt);
    tool.x += (goal.x - tool.x) * ease;
    tool.z += (goal.z - tool.z) * ease;
    needle += ((stage !== 'stir' ? 0 : holding ? 1 : 0.35) - needle) * ease;
    if (stage === 'tamping') {
      press = calm.matches ? 1 : Math.min(1, press + dt / 1.8);
      if (press === 1) stage = 'done';
    }
    return { view: [0, PITCH], tool: [tool.x, tool.z], fine: 0.65, needle, press, clumps: clumps.flatMap((c) => [c.x, c.z, c.size]) };
  }, 0.8);

  /** Where the pointer touches the coffee. Same camera as the shader. */
  function toPlane(e: PointerEvent & { currentTarget: HTMLElement }) {
    const box = e.currentTarget.getBoundingClientRect();
    const sx = (((e.clientX - box.left) / box.width) * 2 - 1) * (box.width / box.height);
    const sy = 1 - ((e.clientY - box.top) / box.height) * 2;
    const [sin, cos] = [Math.sin(PITCH), Math.cos(PITCH)];
    const dy = sy * cos - 2.9 * sin;
    const far = (-4.2 * sin) / dy;
    const p = { x: sx * far, z: -4.2 * cos + (sy * sin + 2.9 * cos) * far };
    const r = Math.hypot(p.x, p.z);
    return r > 0.88 ? { x: (p.x / r) * 0.88, z: (p.z / r) * 0.88 } : p;
  }
  function stir(e: PointerEvent & { currentTarget: HTMLElement }) {
    if (stage !== 'stir') return;
    const p = toPlane(e);
    const moved = Math.hypot(p.x - goal.x, p.z - goal.z);
    goal = p;
    if (!holding) return;
    for (const c of clumps) {
      const near = Math.exp(-((c.x - p.x) ** 2 + (c.z - p.z) ** 2) / 0.05);
      c.size = Math.max(0, c.size - near * moved * 0.55);
      if (c.size < 0.035) c.size = 0;
    }
    const now = clumps.filter((c) => c.size > 0).length;
    if (now < left) navigator.vibrate?.(8);
    left = now;
  }
  function again() {
    clumps = scatter();
    left = COUNT;
    press = 0;
    stage = 'stir';
  }
  function tamp() {
    for (const c of clumps) c.size = 0;
    left = 0;
    stage = 'tamping';
  }
</script>

<div class="scene">
  <canvas {@attach draw} aria-label={t.basket}
    onpointerdown={(e) => { e.currentTarget.setPointerCapture(e.pointerId); stir(e); holding = true; }}
    onpointermove={stir} onpointerup={() => (holding = false)} onpointercancel={() => (holding = false)}></canvas>
  <div class="row">
    <p aria-live="polite">
      <strong>{stage === 'done' ? t.level : stage === 'tamping' ? t.down : left ? t.drag : t.noClumps}</strong>
    </p>
    {#if stage === 'done'}
      <button class="btn" onclick={again}>{t.again}</button>
    {:else}
      <button class="btn" onclick={tamp} disabled={stage === 'tamping' || left > 0}>{left ? t.left(left) : t.tamp}</button>
    {/if}
  </div>
</div>

<style>
  .scene { display: grid; gap: 0.5rem; }
  canvas { display: block; width: 100%; height: 17rem; touch-action: none; cursor: crosshair; }
  .row { justify-content: space-between; flex-wrap: nowrap; }
  .btn { flex: none; min-width: 6rem; font-variant-numeric: tabular-nums; }
  .btn:disabled { color: var(--muted); cursor: default; }
</style>
