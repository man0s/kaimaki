<script lang="ts">
  import { FREDDO_MILK, FREDDO_TIME, freddoSteps, SUGAR, SWEETNESS, type FreddoKind, type FreddoStep, type Sweetness } from '../core/drinks';
  import { ROASTS } from '../core/roast';
  import { bar, Slosh } from '../gl/bar';
  import shader from '../gl/freddo.frag?raw';
  import { paint } from '../gl/gl';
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
  // What the glass shows: hot coffee, then foam, ice and milk as the steps go by.
  let level = 0.62, foam = 0.42, milk = 0, ice = 1, shake = 0, white = 0;
  let camera: { zoom: number; lift: number } | null = null;
  const scene = paint(room + shader, (dt) => {
    const near = (value: number, to: number, speed: number) => value + (to - value) * (1 - Math.exp(-speed * dt));
    const at = now ? ids.indexOf(now) : ids.length;
    const past = (id: FreddoStep) => ids.includes(id) && at > ids.indexOf(id);
    const part = timer.running ? timer.elapsed : 0;
    const busy = timer.running && now === 'shake';
    const iced = !now || at >= ids.indexOf('ice');
    const topped = kind === 'cappuccino' && (!now || past('milk'));
    const frothing = kind === 'cappuccino' && now === 'milk' ? Math.min(1, part / FREDDO_TIME.milk) : 0;
    white = near(white, topped ? 1 : frothing, 2.5);
    const hot = now === 'pull' ? (timer.running ? Math.min(1, Math.max(0, part - 5) / 22) : 0) : 1;
    const froth = now === 'pull' || now === 'sugar' ? 0 : busy ? Math.min(1, part / FREDDO_TIME.shake) : now === 'shake' ? 0 : 1;
    level = near(level, iced ? 0.60 + 0.20 * white : -0.72 + hot * 0.36 + froth * 0.24, 3);
    foam = near(foam, iced ? 0.36 + 0.14 * white : 0.02 * hot + froth * 0.24, 3);
    milk = near(milk, white > 0.02 ? 1 : 0, 4);
    ice = iced ? Math.min(1, ice + dt * 1.1) : near(ice, 0, 9);
    shake = near(shake, busy ? 1 : 0, 6);
    const to = wide ? { zoom: 0.9, lift: 0 } : { zoom: height < 700 ? 0.44 : 0.72, lift: height < 700 ? 0.36 : 0.28 };
    camera ??= to;
    camera = { zoom: near(camera.zoom, to.zoom, 6), lift: near(camera.lift, to.lift, 6) };
    return { ...camera, shift: wide ? -0.42 : 0, view: 0.3, tilt: slosh.step(dt), level, foam, milk, ice, shake, spin: 0, ...bar() };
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
