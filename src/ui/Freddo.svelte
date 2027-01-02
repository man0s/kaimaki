<script lang="ts">
  import { FRAPPE_COFFEE, FREDDO_KINDS, FREDDO_MILK, FREDDO_RATIO, FREDDO_TIME, freddoSteps, freddoTarget, freddoYield, COLD_SUGAR, SOAK, SWEETNESS, type FreddoKind, type FreddoStep, type Sweetness } from '../core/drinks';
  import { round } from '../core/roast';
  import type { Recipe, Shot } from '../core/types';
  import { bar, Slosh } from '../gl/bar';
  import shader from '../gl/freddo.frag?raw';
  import { paint } from '../gl/gl';
  import portafilter from '../gl/portafilter.glsl?raw';
  import room from '../gl/room.glsl?raw';
  import { frotherSound, machineSound } from '../lib/chime';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';
  import { Timer } from '../lib/timer.svelte';
  import BeanForm from './BeanForm.svelte';
  import Counter from './Counter.svelte';
  import Guided, { type Step } from './Guided.svelte';
  import LastShot from './LastShot.svelte';
  import Recommended from './Recommended.svelte';
  import Review from './Review.svelte';
  import Sheet from './Sheet.svelte';
  import Stage from './Stage.svelte';
  import Stepper from './Stepper.svelte';

  const t = $derived(i18n.t);
  const timer = new Timer();
  const slosh = new Slosh();
  const kind = $derived<FreddoKind>(app.settings.usual?.freddo ?? 'espresso');
  const sweetness = $derived<Sweetness>(app.settings.usual?.freddoSugar ?? 'none');
  let index = $state(-1);
  let open = $state(false);

  const recipe = $derived(app.freddoRecipe);
  const milkMl = $derived(app.settings.milk ?? FREDDO_MILK);
  const usual = $derived(freddoTarget(app.bean?.roast ?? 'medium', recipe.dose, recipe.yield).time.map((s) => s + app.pre) as [number, number]);
  const ids = $derived(freddoSteps(kind, sweetness));
  const now = $derived<FreddoStep | null>(index < 0 ? null : ids[index]!);
  const frappe = $derived(kind === 'frappe');
  const sugar = $derived(COLD_SUGAR[sweetness]);
  const values = $derived<[string, string][]>([
    ...(frappe
      ? [[t.freddo.instant, t.spoons(FRAPPE_COFFEE)] as [string, string]]
      : ([[t.coffeeIn, `${recipe.dose} g`], [t.espressoOut, `${recipe.yield} g`], [t.guide.ratio, `1 : ${round(recipe.yield / recipe.dose, 0.1)}`]] as [string, string][])),
    [t.sugar.label, t.spoons(sugar)],
  ]);
  const steps = $derived<Step[]>(
    ids.map((id) => {
      const [title, text] = t.freddo.steps[id];
      return {
        title: id === 'enjoy' ? `Freddo ${kind}` : id === 'sugar' ? `${title}: ${t.spoons(sugar)}` : title,
        text: id === 'pull' ? `${t.beans.shot(recipe.dose, recipe.yield, Math.round((usual[0] + usual[1]) / 2))}${recipe.grind === null ? '' : t.beans.atGrind(recipe.grind)}. ${text}` : id === 'mix' ? `${t.spoons(FRAPPE_COFFEE).replace(/\.$/, '')}${sugar ? ` + ${t.spoons(sugar).replace(/\.$/, '')} (${t.sugar.label.toLowerCase()})` : ''}. ${text}` : text.replace('{milk}', String(milkMl)),
        clock:
          id === 'pull' ? { kind: 'up', note: t.brew.usually(...usual), stop: t.brew.stop, at: t.brew.at(recipe.yield), start: t.freddo.startShot, soon: usual[0], soonNote: t.brew.usually(...usual), silent: true }
          : id === 'shake' || id === 'milk' || id === 'froth' ? { kind: 'down', seconds: FREDDO_TIME[id], start: t.freddo.startTimer }
          : undefined,
      };
    }),
  );

  // The double for a freddo is a shot like any other. It is in the journal at once, and you taste it at the end.
  interface Pulled { seconds: number; recipe: Recipe; saved: Shot | null }
  let pulled = $state<Pulled | null>(null);
  let rating = $state<Pulled | null>(null);
  const last = $derived(app.bean ? app.shotsOf(app.bean.id).find((s) => s.drink === 'freddo') : undefined);
  const rateLater = (saved: Shot) => (rating = { seconds: saved.time, recipe: saved.recipe, saved });

  function begin() {
    pulled = null;
    index = 0;
  }
  function timed(seconds: number) {
    if (now !== 'pull' || seconds < 10) return;
    pulled = { seconds, recipe: { ...recipe }, saved: null };
    if (!app.bean) return;
    const saved: Shot = {
      id: crypto.randomUUID(), beanId: app.bean.id, at: Date.now(), time: Math.round(seconds), recipe: { ...recipe },
      taste: null, flags: [], grinderId: app.grinder.id, drink: 'freddo', ...(app.pre && { pre: app.pre }),
    };
    pulled.saved = saved;
    void app.addShot(saved);
  }
  function rate() {
    rating = pulled ?? { seconds: (usual[0] + usual[1]) / 2, recipe: { ...recipe }, saved: null };
    index = -1;
  }
  $effect(() => {
    if (!timer.running || !app.settings.sound) return;
    if (now === 'pull') return machineSound(app.pre);
    if (now === 'shake' || now === 'milk' || now === 'froth') return frotherSound(now === 'shake');
  });

  let width = $state(390), height = $state(844);
  const wide = $derived(width / height > 0.9);
  // What the glass shows: the freddo cup with hot coffee and the frother, then the glass with fresh ice, and milk on top.
  let fill = 0.8, foam = 0.36, milk = 0, ice = 1, shake = 0, white = 0, whisk = 0, stand = 0, tip = 0, flow = 0, view = 0.3;
  let straw = 0, machine = 0, wet = 0, pour = 0, blond = 0;
  let cubesIn = 9, since = 0, before: FreddoStep | null = null;
  const POUR = 5; // seconds to pour through the strainer
  let camera: { zoom: number; lift: number } | null = null;
  const scene = paint(room + portafilter + shader, (dt) => {
    const near = (value: number, to: number, speed: number) => value + (to - value) * (1 - Math.exp(-speed * dt));
    since = now === before ? since + dt : 0;
    before = now;
    const at = now ? ids.indexOf(now) : ids.length;
    const part = timer.running ? timer.elapsed : 0;
    const frothing = (now === 'shake' || now === 'froth') && timer.running;
    const straining = now === 'strain';
    const filling = now === 'fill';
    const iced = !now || (frappe ? at >= 2 : at >= ids.indexOf('strain'));
    const topping = kind !== 'cappuccino' ? 0 : !now || at > ids.indexOf('milk') ? 1 : now === 'milk' ? Math.min(1, part / FREDDO_TIME.milk) : 0;
    white = near(white, topping, 2.5);
    milk = near(milk, white > 0.02 ? 1 : 0, 4);

    // Fresh glass, fresh ice: the coffee is still in the other cup for a moment.
    if (straining && since === 0) {
      fill = 0;
      foam = 0;
      ice = 0;
    }
    // A frappé is made in its own glass: a little coffee, a lot of foam, then ice and water.
    if (filling && since === 0) ice = 0;
    const poured = filling ? Math.min(1, Math.max(0, since - 1.2) / 3.5) : 1;
    const beaten = now === 'froth' ? Math.min(1, part / FREDDO_TIME.froth) : now === 'mix' ? 0 : 1;
    // The picture follows the amounts you chose, within what the glass can hold.
    const more = Math.max(-25, Math.min(20, recipe.yield - 50)), topped = Math.max(50, Math.min(more > 5 ? 90 : 130, milkMl));
    const through = straining ? Math.min(1, Math.max(0, since - 1.6) / POUR) : 1;
    const pulling = now === 'pull';
    const run = pulling && timer.running ? Math.max(0, part - app.pre - SOAK) : 0;
    const hot = pulling ? Math.min(1, run / ((usual[0] + usual[1]) / 2 - app.pre - SOAK)) : 1;
    const froth = now === 'shake' ? Math.min(1, part / FREDDO_TIME.shake) : 0;
    fill = near(fill, frappe ? 0.07 + 0.29 * beaten + (iced ? 0.55 * poured : 0) : iced ? (0.80 + 0.003 * more) * through + 0.0012 * topped * white : (0.17 + 0.002 * more) * hot + 0.17 * froth, 4);
    foam = near(foam, frappe ? 0.02 + 0.44 * beaten : iced ? 0.36 * through + 0.0014 * topped * white : 0.02 * hot + 0.22 * froth, 4);
    cubesIn = iced ? 9 : 3;
    ice = iced || now === 'shake' ? Math.min(1, ice + dt * 1.1) : 0;
    shake = near(shake, frothing ? 1 : 0, 6);
    straw = near(straw, frappe && (!now || now === 'sip') ? 1 : 0, 4);
    whisk = near(whisk, now === 'shake' || now === 'froth' ? 1 : 0, 5);
    machine = near(machine, pulling ? 1 : 0, 5);
    wet = near(wet, pulling && timer.running ? Math.max(0, Math.min(1, (part - app.pre - 1.8) / 4.2)) : 0, 8);
    pour = near(pour, Math.min(1, run / 3), 6);
    blond = near(blond, Math.min(1, run / ((usual[1] - app.pre) * 1.1 - SOAK)), 4);
    stand = frappe ? 0 : near(stand, iced ? 0 : 1, 6);
    tip = near(tip, straining && since < POUR + 2.4 ? 1 : 0, 4);
    view = near(view, frappe && !iced ? 0.42 : iced ? 0.3 : 0.66, 4);
    flow = near(flow, straining && since > 1.4 && through < 1 ? 1 : 0, 8);
    const small = height < 700;
    const to = wide ? { zoom: straining ? 0.62 : 0.8, lift: straining ? -0.18 : -0.04 }
      : (pulling || now === 'shake') && small ? { zoom: 0.4, lift: 0.56 }
      : straining ? { zoom: small ? 0.32 : 0.48, lift: small ? 0.33 : 0.2 }
      : iced || frappe ? { zoom: small ? 0.42 : 0.7, lift: small ? 0.36 : 0.28 }
      : { zoom: small ? 0.46 : 0.7, lift: small ? 0.42 : 0.36 };
    camera ??= to;
    camera = { zoom: near(camera.zoom, to.zoom, 4), lift: near(camera.lift, to.lift, 4) };
    return { ...camera, shift: wide ? -0.42 : 0, view, tilt: slosh.step(dt), stand, tip, straw, machine, wet, pour, blond, fill, foam, milk, ice, cubesIn, shake, whisk, flow, spin: 0, ...bar() };
  }, 0.75);
</script>

<h1 class="hidden">Freddo</h1>
<Stage {scene} {slosh} bind:width bind:height drinks>
  {#if index < 0}
    <Counter bind:open {values} flow={!frappe}>
      <fieldset class="choice">
        <legend class="hidden">{t.sugar.label}</legend>
        {#each SWEETNESS as s (s)}<label><input type="radio" name="sweetness" value={s} checked={sweetness === s} onchange={() => app.saveUsual({ freddoSugar: s })} />{t.sugar[s]}</label>{/each}
      </fieldset>
      {#if !frappe}
        <Stepper row label={t.coffeeIn} value={recipe.dose} step={0.5} min={5} max={30} unit="g" onchange={(v) => app.saveSettings({ freddoDose: v === app.dose ? undefined : v })} />
        {#if recipe.grind !== null && app.bean}
          {const bean = $derived(app.bean)}
          <Stepper row label={t.grinder} value={recipe.grind} step={app.gear.grindStep} onchange={(grind) => app.setFreddo(bean, { ...recipe, grind })} />
        {/if}
        <Stepper row label={t.espressoOut} value={app.freddo} step={0.5} min={20} max={90} unit="g" onchange={(freddo) => app.saveSettings({ freddo })} />
        {#if kind === 'cappuccino'}<Stepper row label={t.freddo.milk} value={milkMl} step={10} min={30} max={200} unit="ml" onchange={(milk) => app.saveSettings({ milk })} />{/if}
        <Recommended coffee={recipe.dose} out={recipe.yield} unit="g" ratio={FREDDO_RATIO} onreset={app.freddo === freddoYield(app.dose) && recipe.dose === app.dose ? undefined : () => app.saveSettings({ freddo: undefined, freddoDose: undefined })} />
      {/if}
    </Counter>
    {#if !open}
      <fieldset class="choice">
        <legend class="hidden">{t.freddo.kind}</legend>
        {#each FREDDO_KINDS as k (k)}<label><input type="radio" name="kind" value={k} checked={kind === k} onchange={() => app.saveUsual({ freddo: k })} />{t.freddo[k]}</label>{/each}
      </fieldset>
    {/if}
    {#if !open && !frappe && last}<LastShot shot={last} onrate={() => rateLater(last)} />{/if}
    <button class="btn primary go" onclick={begin}>{frappe ? t.freddo.frappeStart : t.freddo.start}</button>
  {:else}
    <Guided {steps} bind:index {timer} ontimed={timed} onclose={() => (index = -1)} onrate={frappe ? undefined : rate} />
  {/if}
</Stage>
{#if rating && app.bean}
  <Review bean={app.bean} seconds={rating.seconds} recipe={rating.recipe} drink="freddo" saved={rating.saved} onclose={() => (rating = null)} />
{:else if rating}
  <Sheet label={t.brew.which} onclose={() => (rating = null)}>
    <h1>{t.brew.which}</h1>
    <BeanForm ondone={() => {}} />
    <button class="btn plain" onclick={() => (rating = null)}>{t.cancel}</button>
  </Sheet>
{/if}

<style>
  fieldset { flex-wrap: nowrap; padding-block: 0.4rem 0.6rem; }
  fieldset label { padding-inline: 0.3rem; font-size: 0.92rem; min-height: 2.75rem; }
</style>
