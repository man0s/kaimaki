<script lang="ts">
  import type { Timer } from '../lib/timer.svelte';

  interface Props { timer: Timer; /** What the clock shows, when not the plain seconds */ time?: string; note: string; stop: string; at?: string; urgent?: boolean; onstop: () => void }
  let { timer, time, note, stop, at, urgent = false, onstop }: Props = $props();
</script>

<div class="shot">
  <div><span class="time" role="timer">{time ?? timer.elapsed.toFixed(1)}</span><p class={{ urgent }} aria-live={urgent ? 'assertive' : 'off'}>{note}</p></div>
  <button class="btn primary" onclick={onstop}>{stop}{#if at}<br /><small>{at}</small>{/if}</button>
</div>

<style>
  .shot { display: grid; grid-template-columns: 1fr auto; align-items: center; gap: 1rem; padding-block: 0.4rem 0.6rem; }
  .time { display: block; font-size: 4.25rem; font-weight: 300; line-height: 1; letter-spacing: -0.06em; font-variant-numeric: tabular-nums; }
  button { width: 7.5rem; min-height: 7.5rem; padding: 0.4rem; border-radius: 50%; font-size: 1.2rem; line-height: 1.2; }
  small { font-size: 1rem; font-weight: 600; }
  p { font-variant-numeric: tabular-nums; }
  .urgent { font-weight: 750; color: var(--accent); }
</style>
