<script lang="ts">
  import { onDestroy } from 'svelte';
  import { GRIND_STEPS, predictTime } from '../core/grinder';
  import { daysOffRoast, freshness, ROASTS, scale } from '../core/roast';
  import type { Recipe } from '../core/types';
  import { Slosh, type Camera } from '../gl/bar';
  import { pourScene } from '../gl/pour';
  import { allowSound, machineSound } from '../lib/chime';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';
  import { Timer } from '../lib/timer.svelte';
  import BeanForm from './BeanForm.svelte';
  import Logo from './Logo.svelte';
  import Review from './Review.svelte';
  import Running from './Running.svelte';
  import Stage from './Stage.svelte';
  import Stepper from './Stepper.svelte';

  const t = $derived(i18n.t);
  const timer = new Timer();
  onDestroy(() => {
    timer.cancel();
    app.brewing = false;
  });

  $effect(() => (timer.running && app.settings.sound ? machineSound(app.pre) : undefined));

  let reviewing = $state<number | null>(null);
  let keepRatio = $state(true);
  let open = $state(false);

  const bean = $derived(app.bean);
  const profile = $derived(ROASTS[bean?.roast ?? 'medium']);
  const next = $derived(bean?.next);
  const days = $derived(bean ? daysOffRoast(bean.roastedOn) : null);
  const model = $derived(bean ? app.model(bean) : null);
  const expected = $derived(model && next?.grind != null ? predictTime(model, next.grind, next.yield, app.gear) : null);
  const grindStep = $derived(app.gear.grindStep);
  const values = $derived(
    next
      ? [
          [t.coffeeIn, `${next.dose} g`],
          [t.inCup, `${next.yield} g`],
          [t.grinder, next.grind === null ? t.brew.add : `${next.grind}`],
          ...(app.settings.hasTemp ? [[t.water, `${next.temp ?? profile.temp[1]}°`]] : []),
        ]
      : [],
  );

  const many = $derived(app.settings.grinders.length > 1);
  const drift = $derived(bean ? app.drift(bean) : null);
  // Only on the grinder it belongs to. The other one has a number of its own.
  const left = $derived(bean ? app.left(bean) : null);
  const best = $derived(bean?.best?.grinderId === app.grinder.id ? bean.best : null);
  const strayed = $derived(best && next ? (Object.keys(next) as (keyof Recipe)[]).some((k) => next[k] !== best.recipe[k]) : false);

  const set = (change: Partial<Recipe>) => bean && app.setNext(bean, { ...bean.next, ...change });

  function start() {
    open = false;
    if (app.settings.sound) allowSound();
    app.brewing = true;
    timer.start();
  }
  function stop() {
    timer.stop();
    app.brewing = false;
    reviewing = timer.elapsed;
  }

  const slosh = new Slosh();
  // The glass moves up to make room when the tray opens, and to the side on a wide screen.
  let width = $state(390);
  let height = $state(844);
  const goal = $derived<Camera>(
    width / height > 0.9 ? { zoom: timer.running ? 0.68 : 0.95, lift: timer.running ? -0.22 : 0.04, shift: -0.42, view: timer.running ? -0.09 : 0.3 }
    : timer.running ? (height < 700 ? { zoom: 0.74, lift: 0.14, shift: 0, view: -0.09 } : { zoom: 0.94, lift: 0, shift: 0, view: -0.09 })
    : open ? { zoom: height < 700 ? 0.5 : 0.72, lift: height < 700 ? 0.6 : 0.44, shift: 0, view: 0.36 }
    : { zoom: height < 700 ? 0.72 : 0.9, lift: height < 700 ? 0.2 : 0.13, shift: 0, view: 0.325 },
  );
  const scene = pourScene({ timer, slosh, time: () => profile.time, pre: () => app.pre, camera: () => goal });
</script>

{#if !bean || !next}
  <div class="stack">
    <Logo />
    <h1>{t.brew.welcome}</h1>
    <p>{t.brew.how}</p>
    <h2>{t.brew.which}</h2>
    <BeanForm ondone={() => {}} />
  </div>
{:else}
  <Stage {scene} {slosh} bind:width bind:height drinks>
    {#snippet side()}
      <div class="beans">
        <label class="hidden" for="bean">{t.brew.beans}</label>
        <select id="bean" value={bean.id} onchange={(e) => app.saveSettings({ activeBeanId: e.currentTarget.value })}>
          {#each app.beans as b (b.id)}<option value={b.id}>{b.name}</option>{/each}
        </select>
        <p>{t.roast[bean.roast]}{#if days !== null}, {t.brew.age(days)}{#if freshness(bean.roast, days) === 'resting'}, {t.brew.resting}{/if}{/if}</p>
        {#if left && left.shots <= 3}<p>{left.shots > 0 ? t.beans.few(left.shots) : t.beans.empties}</p>{/if}
      </div>
    {/snippet}

    {#if timer.running}
      <Running {timer} note={t.brew.usually(profile.time[0] + app.pre, profile.time[1] + app.pre)} stop={t.brew.stop} at={t.brew.at(next.yield)} onstop={stop} />
    {:else}
      <button class="values" aria-expanded={open} aria-controls="counter" aria-label={open ? t.brew.closeRecipe : t.brew.openRecipe} onclick={() => (open = !open)}>
        {#if open}<span class="grip"></span>
        {:else}{#each values as [label, text] (label)}<span><b>{text}</b>{label}</span>{/each}{/if}
      </button>
      <div class={['counter', { open }]} id="counter" inert={!open}>
        <div>
          <Stepper row label={t.coffeeIn} value={next.dose} step={0.5} min={5} max={30} unit="g" onchange={(dose) => app.setNext(bean, keepRatio ? scale(next, dose) : { ...next, dose })} />
          <Stepper row label={t.inCup} value={next.yield} step={1} min={5} max={120} unit="g" onchange={(v) => set({ yield: v })} />
          {#if many}
            <div class="add"><label for="grinder">{t.grinder}</label>
              <select id="grinder" class="step" value={app.grinder.id} onchange={(e) => app.useGrinder(e.currentTarget.value)}>
                {#each app.settings.grinders as g, i (g.id)}<option value={g.id}>{g.name || t.setup.nth(i + 1)}</option>{/each}
              </select>
            </div>
          {/if}
          {#if next.grind === null}
            <div class="add">{many ? t.guide.grind : t.grinder}<button class="btn" onclick={() => set({ grind: 10 })}>{t.brew.addNumber}</button></div>
          {:else}
            <Stepper row label={many ? t.guide.grind : t.grinder} value={next.grind} step={grindStep} onchange={(v) => set({ grind: v })}>
              {#snippet extra()}
                <select class="step" aria-label={t.setup.step} value={grindStep} onchange={(e) => app.setGrinder({ grindStep: Number(e.currentTarget.value) })}>
                  {#each [...new Set([...GRIND_STEPS, grindStep])].sort((a, b) => a - b) as s (s)}<option value={s}>± {s}</option>{/each}
                </select>
              {/snippet}
            </Stepper>
          {/if}
          {#if app.settings.hasTemp}
            <Stepper row label={t.water} value={next.temp ?? profile.temp[1]} step={1} min={80} max={100} unit="°C" onchange={(v) => set({ temp: v })} />
          {/if}
          <label class="keep"><input type="checkbox" bind:checked={keepRatio} /> {t.brew.keepRatio((next.yield / next.dose).toFixed(1))}</label>
          {#if expected}<p class="note">{t.brew.expected(Math.round(expected + app.pre))}</p>{/if}
        </div>
      </div>
      {#if !open && drift}
        <button class="hint" onclick={() => app.followDrift(bean, drift)}>{t.brew.faster(drift.seconds)} <b>{t.brew.grindAt(drift.grind)}</b></button>
      {:else if !open && best && strayed}
        <button class="hint" onclick={() => app.brewAgain(bean, best.recipe, best.grinderId)}><b>{t.brew.back}</b></button>
      {:else if !open && app.remind}
        <a class="hint" href="#beans">{t.backup.remind(app.unsaved)}</a>
      {/if}
      <button class="btn primary go" onclick={start}>{t.brew.start}</button>
      <button class="late" onclick={() => (reviewing = 28 + app.pre)}>{t.brew.already}</button>
    {/if}
  </Stage>
  {#if reviewing !== null}
    <Review {bean} seconds={reviewing} onclose={() => (reviewing = null)} />
  {/if}
{/if}

<style>
  .beans { display: grid; grid-template-columns: minmax(0, 1fr); flex: 1; justify-items: end; min-width: 0; line-height: 1.35; }
  .beans p { color: var(--muted); }
  select { max-width: 100%; border: 0; padding: 0; background: none; font-weight: 700; text-align: end; text-align-last: end; text-overflow: ellipsis; cursor: pointer; }
  .step { min-height: 2.75rem; font-size: 0.9rem; color: var(--accent); text-align: start; text-align-last: start; }
  option { color: CanvasText; background: Canvas; }
  .grip { place-self: center; width: 3rem; height: 0.3rem; border-radius: 1rem; background: var(--muted); }
  .counter { display: grid; grid-template-rows: 0fr; opacity: 0; transition: grid-template-rows 0.45s cubic-bezier(0.3, 0, 0.1, 1), opacity 0.3s; }
  .counter.open { grid-template-rows: 1fr; opacity: 1; }
  .counter > div { overflow: hidden; min-height: 0; }
  .counter > div > :global(* + *) { border-top: 1px solid color-mix(in oklab, var(--ink) 16%, transparent); }
  .add { display: flex; justify-content: space-between; align-items: center; padding-block: 0.35rem; font-weight: 600; }
  a.hint { color: inherit; }
  .hint { min-height: 2.75rem; padding: 0.3rem 0.5rem; border: 0; background: none; text-align: center; line-height: 1.35; }
  .hint b { color: var(--accent); }
  .keep { display: flex; gap: 0.6rem; align-items: center; min-height: 3rem; }
  .keep input { width: 1.25rem; height: 1.25rem; accent-color: var(--accent); }
  .note { padding-block: 0.6rem; text-align: center; }
</style>
