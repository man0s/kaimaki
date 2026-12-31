<script lang="ts" module>
  export interface Step {
    title: string;
    text: string;
    /** up: a clock you stop. down: a countdown that moves on by itself. */
    clock?: { kind: 'up'; note: string; stop: string; at?: string; start: string; soon?: number; soonNote?: string; /** Only a vibration when it is soon, no bell */ silent?: boolean } | { kind: 'down'; seconds: number; start: string };
  }
</script>

<script lang="ts">
  import { onDestroy } from 'svelte';
  import { allowSound, buzz, chime } from '../lib/chime';
  import { clock } from '../lib/describe';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';
  import type { Timer } from '../lib/timer.svelte';
  import Running from './Running.svelte';

  interface Props { steps: Step[]; index: number; timer: Timer; /** Called when a clock stops, with its seconds */ ontimed?: (seconds: number) => void; onclose: () => void; /** Asks how it tastes at the end */ onrate?: (() => void) | undefined }
  let { steps, index = $bindable(), timer, ontimed, onclose, onrate }: Props = $props();

  const t = $derived(i18n.t);
  const step = $derived(steps[index]!);
  const last = $derived(index === steps.length - 1);
  const left = $derived(step.clock?.kind === 'down' ? step.clock.seconds - timer.elapsed : 0);
  const soon = $derived(step.clock?.kind === 'up' && step.clock.soon !== undefined && timer.elapsed >= step.clock.soon);

  app.brewing = true;
  onDestroy(() => {
    timer.cancel();
    app.brewing = false;
  });
  $effect(() => {
    if (timer.running && step.clock?.kind === 'down' && left <= 0) {
      chime(2);
      finish(true);
    }
  });
  $effect(() => {
    if (!timer.running || !soon) return;
    if (step.clock?.kind === 'up' && step.clock.silent) buzz();
    else chime(1);
  });

  function start() {
    allowSound();
    timer.start();
  }
  function finish(quiet = false) {
    timer.stop(quiet);
    ontimed?.(timer.elapsed);
    index += 1;
  }
</script>

<div class="progress" aria-hidden="true">{#each steps as s, i (s)}<i class={{ on: i <= index }}></i>{/each}</div>
<div class="words" aria-live="polite">
  <h2>{step.title}</h2>
  <p>{step.text}</p>
</div>
{#if timer.running && step.clock?.kind === 'up'}
  <Running {timer} time={clock(timer.elapsed)} note={soon ? step.clock.soonNote! : step.clock.note} urgent={soon} stop={step.clock.stop} at={step.clock.at} onstop={() => finish()} />
{:else if timer.running}
  <Running {timer} time={clock(Math.max(0, Math.ceil(left)))} note="" stop={t.done} onstop={() => finish()} />
{:else}
  {#if step.clock}<button class="btn primary go" onclick={start}>{step.clock.start}</button>
  {:else if last && onrate}
    <button class="btn primary go" onclick={onrate}>{t.review.title}</button>
    <button class="late" onclick={onclose}>{t.done}</button>
  {:else}<button class="btn primary go" onclick={() => (last ? onclose() : (index += 1))}>{last ? t.done : t.next}</button>{/if}
  {#if !last}
    <div class="ends">
      <button class="late" onclick={onclose}>{t.cancel}</button>
      {#if step.clock}<button class="late" onclick={() => (index += 1)}>{t.greek.skip}</button>{/if}
    </div>
  {/if}
{/if}

<style>
  .progress { display: flex; gap: 0.35rem; padding-block: 0.3rem 0.8rem; }
  i { flex: 1; height: 0.25rem; border-radius: 1rem; background: var(--glass); transition: background 0.4s; }
  i.on { background: var(--accent); }
  .words { display: grid; gap: 0.3rem; padding-bottom: 0.9rem; }
  h2 { font-size: 1.5rem; }
  .ends { display: flex; justify-content: space-around; }
</style>
