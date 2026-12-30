<script lang="ts">
  interface Props { label: string; from: string; to: string; value: number; min?: number; max?: number; step?: number; text: string }
  let { label, from, to, value = $bindable(), min = 0, max = 1, step = 0.01, text }: Props = $props();
</script>

<label class="slider">
  <span class="hidden">{label}</span>
  <input type="range" {min} {max} {step} bind:value aria-valuetext={text} />
  <span class="ends" aria-hidden="true"><span>{from}</span><span>{to}</span></span>
</label>

<style>
  .slider { display: grid; }
  input { appearance: none; width: 100%; height: 2.75rem; margin: 0; background: none; cursor: grab; touch-action: pan-y; }
  input:active { cursor: grabbing; }
  input::-webkit-slider-runnable-track { height: 0.4rem; border-radius: 1rem; background: var(--ink); }
  input::-moz-range-track { height: 0.4rem; border-radius: 1rem; background: var(--ink); }
  input::-webkit-slider-thumb { appearance: none; width: 2rem; height: 2rem; margin-top: -0.8rem; border: 4px solid var(--surface); border-radius: 50%; background: var(--accent); box-shadow: 0 2px 8px #0005; transition: scale 0.3s var(--spring); }
  input::-moz-range-thumb { width: 1.6rem; height: 1.6rem; border: 4px solid var(--surface); border-radius: 50%; background: var(--accent); box-shadow: 0 2px 8px #0005; }
  input:active::-webkit-slider-thumb { scale: 1.2; }
  .ends { display: flex; justify-content: space-between; font-weight: 600; font-size: 0.95rem; }
</style>
