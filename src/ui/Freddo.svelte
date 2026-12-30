<script lang="ts">
  import { FREDDO_MILK, FREDDO_TIME, freddoSteps, SUGAR, SWEETNESS, type FreddoKind, type FreddoStep, type Sweetness } from '../core/drinks';
  import { ROASTS } from '../core/roast';
  import { bar, Slosh } from '../gl/bar';
  import shader from '../gl/freddo.frag?raw';
  import { paint } from '../gl/gl';
  import portafilter from '../gl/portafilter.glsl?raw';
  import room from '../gl/room.glsl?raw';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';
  import { Timer } from '../lib/timer.svelte';
  import Guided, { type Step } from './Guided.svelte';
  import Stage from './Stage.svelte';

  const t = $derived(i18n.t);
  const timer = new Timer();
  const slosh = new Slosh();
  let kind = $state<FreddoKind>('espresso');
  let sweetness = $state<Sweetness>('none');
  let index = $state(-1);

  const recipe = $derived(app.bean?.next ?? { dose: 18, yield: 36 });
  const usual = $derived(ROASTS[app.bean?.roast ?? 'medium'].time);
  const ids = $derived(freddoSteps(kind, sweetness));
  const now = $derived<FreddoStep | null>(index < 0 ? null : ids[index]!);
  const steps = $derived<Step[]>(
    ids.map((id) => {
      const [title, text] = t.freddo.steps[id];
      return {
        title: id === 'enjoy' ? `Freddo ${kind}` : id === 'sugar' ? `${title}: ${t.spoons(SUGAR[sweetness] * 2)}` : title,
        text: id === 'pull' ? `${t.beans.shot(recipe.dose, recipe.yield, Math.round((usual[0] + usual[1]) / 2))}. ${text}` : text,
        clock:
          id === 'pull' ? { kind: 'up', note: t.brew.usually(...usual), stop: t.brew.stop, at: t.brew.at(recipe.yield), start: t.freddo.startShot }
          : id === 'shake' || id === 'milk' ? { kind: 'down', seconds: FREDDO_TIME[id], start: t.freddo.startTimer }
          : undefined,
      };
    }),
  );

  let width = $state(390), height = $state(844);
  const wide = $derived(width / height > 0.9);
  // What the glass shows: the freddo cup with hot coffee and the frother, then the glass with fresh ice, and milk on top.
  let fill = 0.8, foam = 0.36, milk = 0, ice = 1, shake = 0, white = 0, whisk = 0, stand = 0, tip = 0, flow = 0, view = 0.3;
  let machine = 0, wet = 0, pour = 0, blond = 0;
  let cubesIn = 9, since = 0, before: FreddoStep | null = null;
  const SOAK = 5; // seconds before the first drops fall
  const POUR = 5; // seconds to pour through the strainer
  let camera: { zoom: number; lift: number } | null = null;
  const scene = paint(room + portafilter + shader, (dt) => {
    const near = (value: number, to: number, speed: number) => value + (to - value) * (1 - Math.exp(-speed * dt));
    since = now === before ? since + dt : 0;
    before = now;
    const at = now ? ids.indexOf(now) : ids.length;
    const part = timer.running ? timer.elapsed : 0;
    const frothing = now === 'shake' && timer.running;
    const straining = now === 'strain';
    const iced = !now || at >= ids.indexOf('strain');
    const topping = kind !== 'cappuccino' ? 0 : !now || at > ids.indexOf('milk') ? 1 : now === 'milk' ? Math.min(1, part / FREDDO_TIME.milk) : 0;
    white = near(white, topping, 2.5);
    milk = near(milk, white > 0.02 ? 1 : 0, 4);

    // Fresh glass, fresh ice: the coffee is still in the other cup for a moment.
    if (straining && since === 0) {
      fill = 0;
      foam = 0;
      ice = 0;
    }
    const through = straining ? Math.min(1, Math.max(0, since - 1.6) / POUR) : 1;
    const pulling = now === 'pull';
    const run = pulling && timer.running ? Math.max(0, part - SOAK) : 0;
    const hot = pulling ? Math.min(1, run / ((usual[0] + usual[1]) / 2 - SOAK)) : 1;
    const froth = now === 'shake' ? Math.min(1, part / FREDDO_TIME.shake) : 0;
    fill = near(fill, iced ? 0.80 * through + 0.12 * white : 0.17 * hot + 0.17 * froth, 4);
    foam = near(foam, iced ? 0.36 * through + 0.14 * white : 0.02 * hot + 0.22 * froth, 4);
    cubesIn = iced ? 9 : 3;
    ice = iced || now === 'shake' ? Math.min(1, ice + dt * 1.1) : 0;
    shake = near(shake, frothing ? 1 : 0, 6);
    whisk = near(whisk, now === 'shake' ? 1 : 0, 5);
    machine = near(machine, pulling ? 1 : 0, 5);
    wet = near(wet, pulling && timer.running ? Math.max(0, Math.min(1, (part - 1.8) / 4.2)) : 0, 8);
    pour = near(pour, Math.min(1, run / 3), 6);
    blond = near(blond, Math.min(1, run / (usual[1] * 1.1 - SOAK)), 4);
    stand = near(stand, iced ? 0 : 1, 6);
    tip = near(tip, straining && since < POUR + 2.4 ? 1 : 0, 4);
    view = near(view, iced ? 0.3 : pulling ? 0.55 : 0.66, 4);
    flow = near(flow, straining && since > 1.4 && through < 1 ? 1 : 0, 8);
    const small = height < 700;
    const to = wide ? { zoom: pulling ? 0.62 : straining ? 0.62 : 0.8, lift: pulling ? -0.34 : straining ? -0.18 : -0.04 }
      : pulling ? { zoom: small ? 0.36 : 0.56, lift: small ? 0.42 : 0.15 }
      : straining ? { zoom: small ? 0.32 : 0.48, lift: small ? 0.33 : 0.2 }
      : iced ? { zoom: small ? 0.42 : 0.7, lift: small ? 0.36 : 0.28 }
      : { zoom: small ? 0.46 : 0.7, lift: small ? 0.42 : 0.36 };
    camera ??= to;
    camera = { zoom: near(camera.zoom, to.zoom, 4), lift: near(camera.lift, to.lift, 4) };
    return { ...camera, shift: wide ? -0.42 : 0, view, tilt: slosh.step(dt), stand, tip, machine, wet, pour, blond, fill, foam, milk, ice, cubesIn, shake, whisk, flow, spin: 0, ...bar() };
  }, 0.85);
</script>

<h1 class="hidden">Freddo</h1>
<Stage {scene} {slosh} bind:width bind:height drinks>
  {#if index < 0}
    <div class="pick">
      <fieldset class="choice">
        <legend class="hidden">{t.freddo.kind}</legend>
        {#each ['espresso', 'cappuccino'] as const as k (k)}<label><input type="radio" name="kind" value={k} bind:group={kind} />{t.freddo[k]}</label>{/each}
      </fieldset>
      <fieldset class="choice small">
        <legend class="hidden">{t.sugar.label}</legend>
        {#each SWEETNESS as s (s)}<label><input type="radio" name="sweetness" value={s} bind:group={sweetness} />{t.sugar[s]}</label>{/each}
      </fieldset>
    </div>
    <div class="values">
      <span><b>{recipe.yield} g</b>{t.drinks.espresso}</span>
      {#if kind === 'cappuccino'}<span><b>{FREDDO_MILK} ml</b>{t.freddo.milk}</span>{/if}
      <span><b>{t.spoons(SUGAR[sweetness] * 2)}</b>{t.sugar.label}</span>
    </div>
    <button class="btn primary go" onclick={() => (index = 0)}>{t.freddo.start}</button>
  {:else}
    <Guided {steps} bind:index {timer} onclose={() => (index = -1)} />
  {/if}
</Stage>

<style>
  .pick { display: grid; gap: 0.5rem; padding-block: 0.4rem 0.6rem; }
  .small { flex-wrap: nowrap; }
  .small label { padding-inline: 0.3rem; font-size: 0.92rem; min-height: 2.75rem; }
</style>
