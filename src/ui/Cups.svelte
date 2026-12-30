<script lang="ts">
  import { onDestroy } from 'svelte';
  import { predictTime } from '../core/grinder';
  import { ROASTS } from '../core/roast';
  import { cupTimes, matchTaste, readCups, type Match, type Sense } from '../core/senses';
  import type { Shot } from '../core/types';
  import { Slosh, type Camera } from '../gl/bar';
  import { pourScene } from '../gl/pour';
  import { allowSound, chime, machineSound } from '../lib/chime';
  import { i18n } from '../lib/i18n.svelte';
  import { app, type Advised } from '../lib/store.svelte';
  import { Timer } from '../lib/timer.svelte';
  import Advice from './Advice.svelte';
  import BeanForm from './BeanForm.svelte';
  import Running from './Running.svelte';
  import Sheet from './Sheet.svelte';
  import Stage from './Stage.svelte';

  const SENSES = ['sour', 'sweet', 'bitter'] as const;
  const MATCHES = ['first', 'second', 'third', 'both'] as const;
  const t = $derived(i18n.t);
  const timer = new Timer();
  const slosh = new Slosh();

  let sheet = $state<'taste' | 'short' | null>(null);
  let said = $state<(Sense | null)[]>([null, null, null]);
  let read = $state<ReturnType<typeof readCups> | null>(null);
  let result = $state<{ shot: Shot; diagnosis: Advised } | null>(null);

  const bean = $derived(app.bean);
  const profile = $derived(ROASTS[bean?.roast ?? 'medium']);
  // Your own usual time when the app knows it, otherwise the middle of the window for this roast
  const total = $derived.by(() => {
    const model = bean && app.model(bean);
    const learned = model && bean.next.grind !== null ? predictTime(model, bean.next.grind, bean.next.yield, app.gear) : null;
    return Math.max(18, Math.min(60, learned ?? (profile.time[0] + profile.time[1]) / 2));
  });
  const times = $derived(cupTimes(total).map((at) => at + app.pre) as [number, number, number]);
  const cup = $derived(times.slice(0, 2).filter((at) => timer.elapsed >= at).length);
  const left = $derived(Math.ceil(times[cup]! - timer.elapsed));

  onDestroy(() => {
    timer.cancel();
    app.brewing = false;
  });
  // One bell for each swap, three to stop
  let rung = 0;
  $effect(() => (timer.running && app.settings.sound ? machineSound(app.pre) : undefined));
  $effect(() => {
    if (!timer.running) return;
    const due = times.filter((at) => timer.elapsed >= at).length;
    if (due > rung) chime(due === 3 ? 3 : 1);
    rung = due;
  });

  function start() {
    allowSound();
    rung = 0;
    said = [null, null, null];
    read = null;
    result = null;
    app.brewing = true;
    timer.start();
  }
  function stop() {
    timer.stop();
    app.brewing = false;
    sheet = timer.elapsed < times[1] + 1 ? 'short' : 'taste';
  }
  async function match(which: Match) {
    if (!bean) return;
    const shot: Shot = { id: crypto.randomUUID(), beanId: bean.id, at: Date.now(), time: Math.round(timer.elapsed), recipe: { ...bean.next }, grinderId: app.grinder.id, ...(app.pre && { pre: app.pre }), ...matchTaste(which) };
    await app.addShot(shot);
    const diagnosis = app.diagnose(shot);
    if (diagnosis) result = { shot, diagnosis };
  }
  async function use() {
    if (bean && result) {
      await app.follow(bean, result.diagnosis);
      if (result.diagnosis.kind === 'good') await app.setBest(bean, result.shot);
    }
    sheet = null;
    location.hash = 'brew';
  }

  let width = $state(390), height = $state(844);
  const goal = $derived<Camera>(
    width / height > 0.9 ? { zoom: timer.running ? 0.68 : 0.85, lift: timer.running ? -0.22 : 0, shift: -0.42, view: timer.running ? -0.09 : 0.3 }
    : timer.running ? (height < 700 ? { zoom: 0.74, lift: 0.14, shift: 0, view: -0.09 } : { zoom: 0.94, lift: 0, shift: 0, view: -0.09 })
    : { zoom: height < 700 ? 0.5 : 0.72, lift: height < 700 ? 0.5 : 0.36, shift: 0, view: 0.36 },
  );
  const scene = pourScene({ timer, slosh, time: () => profile.time, pre: () => app.pre, camera: () => goal, swaps: () => [times[0], times[1]] });
</script>

{#if !bean}
  <div class="stack">
    <h1>{t.cups.title}</h1>
    <h2>{t.brew.which}</h2>
    <BeanForm ondone={() => {}} />
  </div>
{:else}
  <Stage {scene} {slosh} bind:width bind:height>
    {#if timer.running}
      <Running {timer} urgent={left <= 3} stop={t.cups.stop} at={t.brew.at(bean.next.yield)} onstop={stop}
        note="{t.cups.cup(cup + 1)}. {cup < 2 ? t.cups.swapIn(left) : left > 0 ? t.cups.stopIn(left) : t.cups.stopNow}" />
    {:else}
      <div class="intro">
        <h1>{t.cups.title}</h1>
        <p>{t.cups.intro}</p>
      </div>
      <button class="btn primary go" onclick={start}>{t.cups.start}</button>
      <a class="late" href="#guide">{t.nav.guide}</a>
    {/if}
  </Stage>
{/if}

{#if sheet === 'short'}
  <Sheet label={t.cups.title} onclose={() => (sheet = null)}>
    <h1>{t.cups.short}</h1>
    <p>{t.cups.shortText}</p>
    <button class="btn primary" onclick={() => (sheet = null)}>{t.cups.again}</button>
  </Sheet>
{:else if sheet === 'taste'}
  <Sheet label={t.cups.title} onclose={() => (sheet = null)}>
    {#if result}
      <Advice diagnosis={result.diagnosis} />
      <p class="muted">{t.cups.saved}</p>
      <button class="btn primary" onclick={use}>{result.diagnosis.kind === 'good' ? t.beans.saveBest : t.review.use}</button>
      <button class="btn plain" onclick={() => (sheet = null)}>{result.diagnosis.kind === 'good' ? t.close : t.review.keep}</button>
    {:else}
      <h1>{t.cups.tasteTitle}</h1>
      <p class="muted">{t.cups.tasteText}</p>
      {#each t.cups.names as name, i (i)}
        <fieldset class="choice cup">
          <legend><svg viewBox="0 0 40 34" width="40" aria-hidden="true">
            <path d="M7 14h24l-2 11q-1 6-7 6h-6q-6 0-7-6z" fill={['#2b1209', '#8a4a20', '#d9a463'][i]} />
            <path d="M4 5h30l-3 20q-1 7-8 7h-8q-7 0-8-7z" fill="none" stroke="var(--muted)" stroke-width="2" />
          </svg>{name}</legend>
          {#each SENSES as s (s)}
            <label><input type="radio" name="cup{i}" value={s} checked={said[i] === s} onchange={() => { said[i] = s; read = null; }} />{t.sense[s]}</label>
          {/each}
        </fieldset>
      {/each}
      {#if !read}
        <button class="btn primary" disabled={said.includes(null)} onclick={() => (read = readCups(said as [Sense, Sense, Sense]))}>{t.cups.read}</button>
      {:else}
        <div class="read" aria-live="polite">
          <h2>{t.cups[read]}</h2>
          <p>{t.cups[`${read}Text`]}</p>
          {#if read === 'swapped'}<p><a href="#taste">{t.cups.exercise}</a></p>{/if}
        </div>
        <h2>{t.cups.mix}</h2>
        <div class="answers">
          {#each MATCHES as m (m)}<button class="btn" onclick={() => match(m)}>{t.cups.match[m]}</button>{/each}
        </div>
      {/if}
    {/if}
  </Sheet>
{/if}

<style>
  .intro { display: grid; gap: 0.4rem; padding-block: 0.5rem 1rem; }
  a.late { display: grid; place-items: center; color: inherit; text-decoration: none; }
  legend { display: flex; align-items: center; gap: 0.6rem; }
  .cup label { flex: 1 1 0; }
  .read { display: grid; gap: 0.4rem; padding: 1rem; border-radius: var(--radius); background: var(--surface); }
  .read a { color: var(--accent); font-weight: 650; }
  .answers { display: grid; grid-template-columns: 1fr 1fr; gap: 0.5rem; }
  .btn:disabled { opacity: 0.45; cursor: default; }
</style>
