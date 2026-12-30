<script lang="ts">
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
  }
  let { label, value, step, min = 0, max = 999, unit = '', onchange, row = false }: Props = $props();
  const id = $props.id();
  const set = (v: number) => onchange(Math.min(max, Math.max(min, round(v, 0.01))));
</script>

<div class={['stepper', { row }]}>
  <label for={id}>{label}</label>
  <div class="control">
    <button aria-label={i18n.t.less(label)} disabled={value <= min} onclick={() => set(value - step)}>−</button>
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
    <button aria-label={i18n.t.more(label)} disabled={value >= max} onclick={() => set(value + step)}>+</button>
  </div>
</div>

<style>
  .stepper { display: grid; gap: 0.15rem; padding: 0.7rem 0.4rem 0.4rem; background: var(--surface); }
  .row { grid-template-columns: 1fr 12rem; align-items: center; padding: 0.35rem 0; background: none; }
  .row label { padding: 0; font-size: 1rem; color: inherit; }
  .row button { background: var(--glass); }
  label { padding-inline: 0.6rem; font-size: 0.9rem; font-weight: 600; color: var(--muted); }
  .control { display: grid; grid-template-columns: 2.75rem minmax(0, 1fr) 2.75rem; align-items: center; }
  button { height: 2.75rem; border: 0; border-radius: 99rem; background: none; font-size: 1.5rem; line-height: 1; color: var(--accent); transition: scale 0.35s var(--spring); }
  button:active { scale: 0.8; }
  button:disabled { opacity: 0.3; }
  .value { display: flex; justify-content: center; align-items: baseline; gap: 0.15rem; min-width: 0; }
  input {
    field-sizing: content; min-width: 1.5ch; max-width: 100%; border: 0; padding: 0; background: none; text-align: center;
    font-size: 1.5rem; font-weight: 700; font-variant-numeric: tabular-nums;
  }
  .unit { font-weight: 600; color: var(--muted); }
</style>
