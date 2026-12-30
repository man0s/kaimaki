<script lang="ts">
  import { onDestroy, type Snippet } from 'svelte';
  import { round } from '../core/roast';
  import { i18n } from '../lib/i18n.svelte';

  interface Props {
    label: string;
    value: number;
    step: number;
    min?: number;
    max?: number;
    unit?: string;
    onchange: (value: number) => void;
    /** Label and buttons on one line */
    row?: boolean;
    /** The buttons walk through these instead of adding a step */
    choices?: number[];
    /** Shown next to the label */
    extra?: Snippet;
  }
  let { label, value, step, min = 0, max = 999, unit = '', onchange, row = false, choices, extra }: Props = $props();
  const id = $props.id();
  const set = (v: number) => onchange(Math.min(max, Math.max(min, round(v, 0.01))));
  const move = (way: 1 | -1) =>
    set(choices ? ((way > 0 ? choices.find((c) => c > value) : choices.findLast((c) => c < value)) ?? value) : value + way * step);

  // Hold a button to keep going.
  let timer: ReturnType<typeof setTimeout> | undefined;
  let held = false;
  const release = () => clearTimeout(timer);
  function press(way: 1 | -1) {
    release();
    held = false;
    const again = () => {
      held = true;
      move(way);
      if (way > 0 ? value < max : value > min) timer = setTimeout(again, 90);
    };
    timer = setTimeout(again, 450);
  }
  const click = (way: 1 | -1) => {
    release();
    if (!held) move(way);
    held = false;
  };
  onDestroy(release);
  const hold = (way: 1 | -1) => ({
    onclick: () => click(way),
    onpointerdown: (e: PointerEvent) => e.button === 0 && press(way),
    onpointerup: release, onpointerleave: release, onpointercancel: release,
    oncontextmenu: (e: Event) => e.preventDefault(),
  });
</script>

<div class={['stepper', { row }]}>
  <div class="name"><label for={id}>{label}</label>{@render extra?.()}</div>
  <div class="control">
    <button aria-label={i18n.t.less(label)} disabled={value <= min} {...hold(-1)}>−</button>
    <span class="value">
      <input
        {id}
        inputmode="decimal"
        value={value}
        onfocus={(e) => e.currentTarget.select()}
        onchange={(e) => {
          const v = Number.parseFloat(e.currentTarget.value.replace(',', '.'));
          if (Number.isFinite(v)) set(v);
          e.currentTarget.value = String(value);
        }}
      />{#if unit}<span class="unit">{unit}</span>{/if}
    </span>
    <button aria-label={i18n.t.more(label)} disabled={value >= max} {...hold(1)}>+</button>
  </div>
</div>

<style>
  .stepper { display: grid; gap: 0.15rem; padding: 0.7rem 0.4rem 0.4rem; background: var(--surface); }
  .row { grid-template-columns: 1fr 10.75rem; align-items: center; padding: 0.35rem 0; background: none; }
  .row label { padding: 0; font-size: 1rem; color: inherit; }
  .row button { background: var(--glass); }
  label { padding-inline: 0.6rem; font-size: 0.9rem; font-weight: 600; color: var(--muted); }
  .name { display: flex; align-items: center; gap: 0.4rem; min-width: 0; }
  .control { display: grid; grid-template-columns: 2.75rem minmax(0, 1fr) 2.75rem; align-items: center; }
  button { height: 2.75rem; border: 0; border-radius: 99rem; background: none; font-size: 1.5rem; line-height: 1; color: var(--accent); touch-action: manipulation; user-select: none; -webkit-user-select: none; transition: scale 0.35s var(--spring); }
  button:active { scale: 0.8; }
  button:disabled { opacity: 0.3; }
  .value { direction: ltr; display: flex; justify-content: center; align-items: baseline; gap: 0.15rem; min-width: 0; }
  input {
    field-sizing: content; min-width: 1.5ch; max-width: 100%; border: 0; padding: 0; background: none; text-align: center;
    font-size: 1.5rem; font-weight: 700; font-variant-numeric: tabular-nums;
  }
  .unit { font-weight: 600; color: var(--muted); }
</style>
