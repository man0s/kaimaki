<script lang="ts">
  import { readBlind, type Sample } from '../core/senses';
  import { bar, Slosh } from '../gl/bar';
  import { calm, paint } from '../gl/gl';
  import glass from '../gl/glass.frag?raw';
  import portafilter from '../gl/portafilter.glsl?raw';
  import room from '../gl/room.glsl?raw';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';

  const SAMPLES = ['sour', 'bitter', 'drying'] as const;
  /** What each drink takes out of the light: cloudy lemon, dark cocoa, amber tea */
  const TINT = { sour: [0.12, 0.2, 0.95], bitter: [1.7, 3.0, 5.5], drying: [0.35, 1.5, 4.2] } as const;
  const COLOR = { sour: '#c9a400', bitter: '#a85a36', drying: '#1b8560' } as const;
  /** How strong each one feels, 0 to 1, by seconds after a sip */
  const FEEL: Record<Sample, (s: number) => number> = {
    sour: (s) => (s < 0.8 ? s / 0.8 : Math.exp(-(s - 0.8) / 1.7)),
    bitter: (s) => 0.92 * (1 - Math.exp(-((s / 2.6) ** 2))) * Math.exp(-Math.max(0, s - 4.5) / 9),
    drying: (s) => 0.85 * (1 - Math.exp(-((s / 5) ** 2))),
  };
  const LONG = 10;

  const t = $derived(i18n.t.senses);
  /** 0: intro, 1 to 3: get to know one, 4: shuffle, 5: guess, 6: check, 7: result */
  let stage = $state(0);
  let said = $state<(Sample | null)[]>([null, null, null]);
  let right = $state<(boolean | null)[]>([null, null, null]);
  const sample = $derived<Sample>(SAMPLES[stage - 1] ?? 'sour');
  const outcome = $derived(stage === 7 ? readBlind(said as Sample[], right as boolean[]) : null);

  const slosh = new Slosh();
  let tint: number[] = [...TINT.sour];
  const scene = paint(room + portafilter + glass, (dt) => {
    const goal = TINT[sample];
    tint = tint.map((v, i) => v + (goal[i]! - v) * (1 - Math.exp(-3 * dt)));
    return { level: 0.08, mark: -2, tilt: slosh.step(dt), heat: 0, clear: 1, tint, spin: 0, pour: 0, blond: 0.6, zoom: 1.0, lift: 0.02, shift: 0, view: 0.325, ...bar() };
  });

  let sip = $state<number | null>(null);
  let frame = 0;
  function drink() {
    cancelAnimationFrame(frame);
    const from = performance.now();
    const tick = () => {
      sip = calm.matches ? Math.floor((performance.now() - from) / 1000) : (performance.now() - from) / 1000;
      if (sip < LONG) frame = requestAnimationFrame(tick);
      else sip = LONG;
    };
    tick();
  }
  $effect(() => () => cancelAnimationFrame(frame));

  const X = (s: number) => 10 + (s / LONG) * 300;
  const Y = (v: number) => 112 - v * 92;
  const curve = $derived(Array.from({ length: 101 }, (_, i) => `${i ? 'L' : 'M'}${X(i / 10).toFixed(1)} ${Y(FEEL[sample](i / 10)).toFixed(1)}`).join(''));

  function go(to: number) {
    cancelAnimationFrame(frame);
    sip = null;
    stage = to;
    if (to === 4) {
      said = [null, null, null];
      right = [null, null, null];
    }
    if (to === 7) void app.saveSettings({ palate: right.filter(Boolean).length });
    scrollTo(0, 0);
  }
</script>

<div class="stack">
  {#if stage === 0}
    <h1>{t.title}</h1>
    <canvas {@attach scene} aria-hidden="true" onpointermove={(e) => e.buttons && slosh.push(e.movementX, e.movementY)}></canvas>
    <p>{t.intro}</p>
    {#if app.settings.palate !== undefined}<p class="muted">{t.last(app.settings.palate)}</p>{/if}
    <button class="btn primary" onclick={() => go(1)}>{t.begin}</button>
    <a class="btn plain" href="#guide">{i18n.t.nav.guide}</a>
  {:else if stage <= 3}
    <h1 style="color:light-dark(color-mix(in oklab, {COLOR[sample]} 75%, black), color-mix(in oklab, {COLOR[sample]} 65%, white))">{t.names[sample]}</h1>
    <canvas {@attach scene} aria-hidden="true" onpointermove={(e) => e.buttons && slosh.push(e.movementX, e.movementY)}></canvas>
    <p>{t.make[sample]}</p>
    <svg viewBox="0 0 320 140" role="img" aria-label="{t.chart}. {t.feel[sample]}">
      <defs><clipPath id="sipped"><rect width={sip === null ? 0 : X(sip)} height="140" style="transition:none" /></clipPath></defs>
      <path d={curve} fill="none" stroke={COLOR[sample]} stroke-width="2.5" opacity="0.4" />
      <g clip-path="url(#sipped)"><path d="{curve}L{X(LONG)} 112L10 112Z" fill={COLOR[sample]} opacity="0.28" /><path d={curve} fill="none" stroke={COLOR[sample]} stroke-width="4" /></g>
      <path d="M10 112H310" stroke="var(--line)" stroke-width="2" />
      <text x="10" y="131">{t.sipAt}</text><text x="310" y="131" text-anchor="end">{t.secondsLater}</text>
      {#if sip !== null}<circle cx={X(sip)} cy={Y(FEEL[sample](sip))} r="8" fill={COLOR[sample]} stroke="var(--surface)" stroke-width="3" />{/if}
    </svg>
    <p class="feel">{t.feel[sample]}</p>
    <button class="btn" onclick={drink}>{sip !== null && sip < LONG ? t.follow : t.sip}</button>
    <button class="btn primary" onclick={() => go(stage + 1)}>{i18n.t.next}</button>
  {:else if stage === 4}
    <h1>{t.blind}</h1>
    <p>{t.blindText}</p>
    <button class="btn primary" onclick={() => go(5)}>{t.ready}</button>
  {:else if stage === 5}
    <h1>{t.blind}</h1>
    {#each said as _, i (i)}
      <fieldset class="choice">
        <legend>{t.cup(i + 1)}</legend>
        {#each SAMPLES as s (s)}<label><input type="radio" name="said{i}" value={s} checked={said[i] === s} onchange={() => (said[i] = s)} />{t.names[s]}</label>{/each}
      </fieldset>
    {/each}
    <button class="btn primary" disabled={said.includes(null)} onclick={() => go(6)}>{t.turn}</button>
  {:else if stage === 6}
    <h1>{t.turn}</h1>
    <p>{t.turnText}</p>
    {#each said as guess, i (i)}
      <fieldset class="choice">
        <legend>{t.cup(i + 1)}: {t.names[guess!]}</legend>
        {#each [true, false] as yes (yes)}<label><input type="radio" name="right{i}" checked={right[i] === yes} onchange={() => (right[i] = yes)} />{yes ? t.right : t.wrong}</label>{/each}
      </fieldset>
    {/each}
    <button class="btn primary" disabled={right.includes(null)} onclick={() => go(7)}>{t.result}</button>
  {:else if outcome}
    <h1 class="score">{t.score(outcome.score)}</h1>
    <p>{outcome.score === 3 ? t.all : outcome.swapsSourBitter ? t.swaps : t.some}</p>
    <a class="btn primary" href="#brew">{t.brew}</a>
    <button class="btn" onclick={() => go(4)}>{t.again}</button>
  {/if}
</div>

<style>
  canvas { display: block; width: 100%; height: 15rem; border-radius: var(--radius); touch-action: pan-y; }
  svg { display: block; width: 100%; border-radius: var(--radius); background: var(--surface); }
  text { font-size: 13px; font-weight: 650; fill: var(--muted); }
  .choice label { flex: 1 1 0; }
  .score { font-size: 3.5rem; color: var(--accent); }
  a.btn { display: grid; place-items: center; text-decoration: none; }
  a.plain { color: var(--muted); }
  .btn:disabled { opacity: 0.45; cursor: default; }
</style>
