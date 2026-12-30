<script lang="ts">
  import BeanFigure from './guide/BeanFigure.svelte';
  import { i18n } from '../lib/i18n.svelte';
  import Cup from './guide/Cup.svelte';
  import Glass from './guide/Glass.svelte';
  import Grind from './guide/Grind.svelte';
  import Puck from './guide/Puck.svelte';
  import Stop from './guide/Stop.svelte';

  const t = $derived(i18n.t.guide);
</script>

<div class="guide">
  <h1>{t.title}</h1>
  <Cup />

  <section>
    <h2>{t.train}</h2>
    <p>{t.trainText}</p>
    <a href="#cups"><strong>{t.cups}</strong><span>{t.cupsText}</span></a>
    <a href="#taste"><strong>{t.taste}</strong><span>{t.tasteText}</span></a>
  </section>

  <section>
    <h2>{t.puck}</h2>
    <Puck />
    <p>{t.puck1}</p>
    <p>{t.puck2}</p>
  </section>

  <section>
    <h2>{t.grind}</h2>
    <Grind />
    <p>{t.grindText}</p>
  </section>

  <section>
    <h2>{t.stop}</h2>
    <Stop />
    <p>{t.stopText}</p>
  </section>

  <section>
    <h2>{t.grams}</h2>
    <Glass />
    <p>{t.gramsText}</p>
  </section>

  <section>
    <h2>{t.roast}</h2>
    <BeanFigure />
    <p>{t.roastText}</p>
  </section>

  <p class="muted">{t.models}</p>
</div>

<style>
  .guide { display: grid; gap: 1.5rem; }
  section { display: grid; gap: 0.9rem; padding-top: 2rem; }
  h2 { font-size: 1.6rem; font-weight: 750; letter-spacing: -0.015em; }
  .guide :global(.read) { display: flex; justify-content: space-between; align-items: baseline; flex-wrap: wrap; gap: 0 1rem; font-variant-numeric: tabular-nums; }
  .guide :global(.read strong) { font-size: 1.25rem; }
  a { display: grid; padding: 1rem 3rem 1rem 1.2rem; border: 1px solid var(--line); border-radius: var(--radius); background: var(--surface) url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cpath d='M9 5l7 7-7 7' fill='none' stroke='%23789' stroke-width='2.5'/%3E%3C/svg%3E") right 1rem center / 1.4rem no-repeat; color: inherit; text-decoration: none; }
  :global([dir='rtl']) a { padding-inline: 1.2rem 3rem; background-position: left 1rem center; background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24'%3E%3Cpath d='M15 5l-7 7 7 7' fill='none' stroke='%23789' stroke-width='2.5'/%3E%3C/svg%3E"); }
  a strong { font-size: 1.15rem; color: var(--accent); }
</style>
