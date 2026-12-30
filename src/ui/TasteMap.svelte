<script lang="ts">
  import type { Shot, Taste } from '../core/types';
  import { tasteWords } from '../lib/describe';
  import { i18n } from '../lib/i18n.svelte';

  interface Props {
    /** Set to make the map editable */
    value?: Taste | null;
    onchange?: (taste: Taste) => void;
    /** Past shots, newest first */
    shots?: Shot[];
  }
  let { value = null, onchange, shots = [] }: Props = $props();
  const id = $props.id();
  const t = $derived(i18n.t);
  const taste = $derived(value ?? { balance: 0, strength: 0 });
  // Sour and bitter at once has no place on the map.
  const past = $derived(shots.filter((s) => s.taste && !s.flags.includes('both')).slice(0, 12));
  const x = (at: Taste) => 50 + at.balance * 44;
  const y = (at: Taste) => 50 - at.strength * 44;

  function move(e: PointerEvent & { currentTarget: HTMLElement }) {
    if (!onchange || (e.type === 'pointermove' && !e.currentTarget.hasPointerCapture(e.pointerId))) return;
    if (e.type === 'pointerdown') e.currentTarget.setPointerCapture(e.pointerId);
    const box = e.currentTarget.getBoundingClientRect();
    const at = (v: number) => Math.round(Math.max(-1, Math.min(1, (v - 0.5) / 0.44)) * 20) / 20;
    onchange({ balance: at((e.clientX - box.left) / box.width), strength: -at((e.clientY - box.top) / box.height) });
  }
</script>

<div class="wrap">
  <!-- The pad is for pointers. The two sliders inside do the same for keyboards and screen readers. -->
  <div class={["map", { edit: onchange }]} role="presentation" onpointerdown={move} onpointermove={move}>
    <span class="top">{t.map.strong}</span><span class="bottom">{t.map.thin}</span>
    <span class="left">{t.map.sour}</span><span class="right">{t.map.bitter}</span>
    <div class="sweet"></div>
    {#each past as shot, i (shot.id)}
      <div class={["past", { latest: i === 0 && !onchange }]} style="left:{x(shot.taste!)}%;top:{y(shot.taste!)}%;opacity:{1 - i * 0.07}"></div>
    {/each}
    {#if onchange}
      <div class={["dot", { unset: !value }]} style="left:{x(taste)}%;top:{y(taste)}%"></div>
      <label class="hidden" for="{id}-b">{t.map.sourBitter}</label>
      <input class="hidden" id="{id}-b" type="range" min="-1" max="1" step="0.1" value={taste.balance}
        aria-valuetext={tasteWords(taste)} oninput={(e) => onchange({ ...taste, balance: e.currentTarget.valueAsNumber })} />
      <label class="hidden" for="{id}-s">{t.map.thinStrong}</label>
      <input class="hidden" id="{id}-s" type="range" min="-1" max="1" step="0.1" value={taste.strength}
        aria-valuetext={tasteWords(taste)} oninput={(e) => onchange({ ...taste, strength: e.currentTarget.valueAsNumber })} />
    {/if}
  </div>
  {#if onchange}<p class="words" aria-live="polite">{value ? tasteWords(value) : t.map.touch}</p>{/if}
</div>

<style>
  .wrap { display: grid; gap: 0.5rem; }
  .map {
    position: relative; aspect-ratio: 1; width: 100%; max-width: 22rem; margin-inline: auto; border-radius: var(--radius); border: 1px solid var(--line);
    background:
      linear-gradient(var(--line), var(--line)) center / 1px 76% no-repeat,
      linear-gradient(var(--line), var(--line)) center / 70% 1px no-repeat,
      linear-gradient(90deg, light-dark(#f2efc4, #35361c), var(--surface) 50%, light-dark(#ead6ca, #3c261c));
  }
  .edit { touch-action: none; cursor: crosshair; }
  .map:has(:focus-visible) { outline: 3px solid var(--accent); outline-offset: 2px; }
  span { position: absolute; font-size: 0.9rem; font-weight: 650; pointer-events: none; user-select: none; }
  .top { top: 0.6rem; left: 50%; translate: -50%; }
  .bottom { bottom: 0.6rem; left: 50%; translate: -50%; }
  .left { left: 0.75rem; top: 50%; translate: 0 -50%; }
  .right { right: 0.75rem; top: 50%; translate: 0 -50%; }
  .sweet { position: absolute; inset: 38%; border-radius: 50%; border: 2px solid var(--leaf); background: color-mix(in oklab, var(--leaf) 16%, transparent); }
  .dot, .past { position: absolute; translate: -50% -50%; border-radius: 50%; pointer-events: none; }
  .dot { width: 2.25rem; height: 2.25rem; background: var(--accent); border: 4px solid var(--surface); box-shadow: 0 2px 10px #0005; transition: left 0.3s var(--spring), top 0.3s var(--spring), scale 0.3s var(--spring); }
  .map:active .dot { transition: scale 0.3s var(--spring); scale: 1.2; }
  .dot.unset { background: none; border-color: var(--muted); border-style: dashed; box-shadow: none; }
  .past { width: 0.7rem; height: 0.7rem; background: var(--muted); }
  .past.latest { width: 1.1rem; height: 1.1rem; background: var(--accent); }
  .words { text-align: center; font-weight: 650; }
</style>
