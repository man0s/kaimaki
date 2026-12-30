<script lang="ts">
  import type { Snippet } from 'svelte';
  import type { Attachment } from 'svelte/attachments';
  import type { Slosh } from '../gl/bar';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';
  import Logo from './Logo.svelte';

  interface Props {
    /** Paints the 3D scene behind everything */
    scene: Attachment<HTMLCanvasElement>;
    slosh?: Slosh;
    width?: number;
    height?: number;
    /** Right side of the header */
    side?: Snippet;
    /** Show the choice between the drinks */
    drinks?: boolean;
    children: Snippet;
  }
  let { scene, slosh, width = $bindable(390), height = $bindable(844), side, drinks = false, children }: Props = $props();
  const t = $derived(i18n.t);
</script>

<svelte:window ondeviceorientation={(e) => slosh?.lean(((e.gamma ?? 0) / 90) * 0.8)} />

<div class="scene" bind:clientWidth={width} bind:clientHeight={height}><canvas {@attach scene} aria-hidden="true"></canvas></div>
<div class="screen" role="presentation" onpointermove={(e) => e.buttons && slosh?.push(e.movementX * 0.35, e.movementY * 0.35)}>
  <div class={['top', { away: app.brewing }]} inert={app.brewing}>
    <header><Logo />{@render side?.()}</header>
    {#if drinks}
      <nav aria-label={t.drinks.label}>
        {#each [['brew', t.drinks.espresso], ['freddo', t.drinks.freddo], ['greek', t.drinks.greek]] as const as [id, label] (id)}
          <a href="#{id}" aria-current={app.tab === id ? 'page' : undefined}>{label}</a>
        {/each}
      </nav>
    {/if}
  </div>
  <div class="tray">{@render children()}</div>
</div>

<style>
  .scene, canvas { position: fixed; inset: 0; width: 100%; height: 100%; }
  .scene { z-index: -1; }
  .screen { display: flex; flex-direction: column; min-height: 100dvh; padding: calc(1.5rem + env(safe-area-inset-top)) 0.9rem calc(5.25rem + env(safe-area-inset-bottom)); touch-action: pan-y; }
  .top { display: grid; grid-template-columns: minmax(0, 1fr); gap: 0.6rem; padding-inline: 0.5rem; transition: opacity 0.4s; }
  .top.away { opacity: 0; }
  header { display: flex; justify-content: space-between; gap: 1rem; min-height: 2.75rem; }
  nav { display: flex; justify-content: center; gap: 0.25rem; }
  a { display: grid; place-items: center; min-height: 2.75rem; padding-inline: clamp(0.6rem, 3.6vw, 1rem); white-space: nowrap; border-radius: 99rem; font-weight: 650; color: inherit; text-decoration: none; }
  a[aria-current] { background: var(--glass); }
  .tray { display: grid; margin-top: auto; padding: 0.75rem 1.1rem 0.6rem; border-radius: 2rem; background: light-dark(#ffffffb8, #ffffff17); backdrop-filter: blur(24px) saturate(1.3); -webkit-backdrop-filter: blur(24px) saturate(1.3); box-shadow: inset 0 1px 0 #ffffff33; }
  .tray :global(.go) { min-height: 3.75rem; border-radius: 1.9rem; font-size: 1.1rem; }
  .tray :global(.late) { min-height: 2.75rem; border: 0; background: none; font-weight: 600; }
  .tray :global(.values) { display: grid; grid-auto-flow: column; grid-auto-columns: 1fr; min-height: 1.75rem; margin-bottom: 0.6rem; padding: 0; border: 0; background: none; text-align: center; line-height: 1.35; }
  .tray :global(.values > span:not(.grip)) { display: grid; padding-block: 0.35rem; }
  .tray :global(.values b) { white-space: nowrap; unicode-bidi: plaintext; font-size: 1.6rem; font-weight: 600; letter-spacing: -0.03em; font-variant-numeric: tabular-nums; }
  .tray :global(.four) { grid-auto-columns: auto; justify-content: space-around; column-gap: 0.5rem; margin-bottom: 0; }
  .tray :global(.four > span) { white-space: nowrap; font-size: 0.95rem; }
  .tray :global(.four b) { font-size: 1.4rem; }
  .tray :global(.change) { color: var(--accent); }
  @media (min-aspect-ratio: 9/10) {
    .screen { width: min(100%, 72rem); margin-inline: auto; }
    nav { justify-content: start; margin-inline-start: -1rem; }
    .tray { width: min(24rem, 46%); align-self: flex-end; margin-block: auto; }
    :global([dir='rtl']) .tray { align-self: flex-start; } /* the cup stands on the left */
  }
</style>
