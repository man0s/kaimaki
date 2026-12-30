<script lang="ts">
  import { greekRecipe, SETTLE, SWEETNESS, type Sweetness } from '../core/drinks';
  import { bar } from '../gl/bar';
  import shader from '../gl/briki.frag?raw';
  import { paint } from '../gl/gl';
  import room from '../gl/room.glsl?raw';
  import { clock } from '../lib/describe';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';
  import { Timer } from '../lib/timer.svelte';
  import Guided, { type Step } from './Guided.svelte';
  import Stage from './Stage.svelte';
  import Stepper from './Stepper.svelte';

  const STEPS = ['mix', 'heat', 'pour', 'settle', 'enjoy'] as const;
  const t = $derived(i18n.t);
  const timer = new Timer();
  let cups = $state(1);
  let sweetness = $state<Sweetness>('medium');
  let index = $state(-1);

  const recipe = $derived(greekRecipe(cups, sweetness));
  const amounts = $derived(`${recipe.water} ml, ${recipe.coffee} g${recipe.sugar ? `, ${t.spoons(recipe.sugar)}` : ''}`);
  /** When the foam rose last time with this many cups. It depends on your stove, so nobody else can tell you. */
  const rose = $derived(app.settings.rises?.[cups]);
  const now = $derived(index < 0 ? null : STEPS[index]!);
  const steps = $derived<Step[]>(
    STEPS.map((id) => {
      const [title, text] = t.greek.steps[id];
      return {
        title,
        text: id === 'mix' ? `${amounts.replace(/\.$/, '')}. ${text}` : text!,
        clock:
          id === 'heat' ? { kind: 'up', note: rose ? t.greek.last(clock(rose)) : t.greek.first, stop: t.greek.rising, start: t.greek.light, soon: rose ? Math.max(20, rose - 25) : 110, soonNote: t.greek.watch }
          : id === 'settle' ? { kind: 'down', seconds: SETTLE, start: t.greek.settle }
          : undefined,
      };
    }) as Step[],
  );
  function timed(seconds: number) {
    if (now === 'heat' && seconds > 30) void app.saveSettings({ rises: { ...app.settings.rises, [cups]: Math.round(seconds) } });
  }

  let width = $state(390), height = $state(844);
  const wide = $derived(width / height > 0.9);
  let close = 1, rise = 0.15, fire = 0, serve = 0, stir = 0, tip = 0, zoom = 0.7;
  const scene = paint(room + shader, (dt) => {
    const near = (value: number, to: number, speed: number) => value + (to - value) * (1 - Math.exp(-speed * dt));
    const heating = now === 'heat' && timer.running;
    // Foam closes over most of the usual time, and climbs only near the end.
    const part = heating ? timer.elapsed / (rose ?? 150) : 0;
    close = near(close, !now ? 1 : now === 'mix' ? 0 : heating ? Math.min(1, Math.max(0, part - 0.15) / 0.7) : now === 'heat' ? 0 : 1, 3);
    rise = near(rise, !now ? 0.15 : heating ? Math.min(0.9, Math.max(0, part - 0.72) * 2.6) : 0, 2);
    fire = near(fire, heating || !now ? 1 : 0, 5);
    serve = near(serve, now === 'settle' || now === 'enjoy' ? 1 : 0, 4);
    stir = near(stir, now === 'mix' ? 1 : 0, 4);
    tip = near(tip, now === 'pour' ? 1 : 0, 3);
    const pouring = now === 'pour';
    zoom = near(zoom, wide ? (pouring ? 0.62 : 0.72) : height < 700 ? (pouring ? 0.36 : 0.43) : pouring ? 0.52 : 0.68, 4);
    return { zoom, lift: wide ? 0 : height < 700 ? 0.38 : 0.32, shift: wide ? -0.42 : 0, view: 0.6, close, rise, fire, serve, stir, tip, spin: 0, ...bar() };
  }, 0.8);
</script>

<h1 class="hidden">{t.drinks.greek}</h1>
<Stage {scene} bind:width bind:height drinks>
  {#if index < 0}
    <Stepper row label={t.greek.cups} value={cups} step={1} min={1} max={4} onchange={(v) => (cups = Math.round(v))} />
    <fieldset class="choice">
      <legend class="hidden">{t.sugar.label}</legend>
      {#each SWEETNESS as s (s)}<label><input type="radio" name="sweetness" value={s} bind:group={sweetness} />{t.sugar[s]}</label>{/each}
    </fieldset>
    <div class="values">
      <span><b>{recipe.water} ml</b>{t.water}</span>
      <span><b>{recipe.coffee} g</b>{t.greek.coffee}</span>
      <span><b>{t.spoons(recipe.sugar)}</b>{t.sugar.label}</span>
    </div>
    <button class="btn primary go" onclick={() => (index = 0)}>{t.greek.start}</button>
  {:else}
    <Guided {steps} bind:index {timer} ontimed={timed} onclose={() => (index = -1)} />
  {/if}
</Stage>

<style>
  fieldset { flex-wrap: nowrap; padding-block: 0.4rem 0.6rem; }
  fieldset label { padding-inline: 0.3rem; font-size: 0.92rem; min-height: 2.75rem; }
</style>
