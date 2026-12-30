<script lang="ts">
  import type { Component } from 'svelte';
  import { registerSW } from 'virtual:pwa-register';
  import { app, type Tab } from './lib/store.svelte';
  import { i18n } from './lib/i18n.svelte';
  import Background from './ui/Background.svelte';
  import Beans from './ui/Beans.svelte';
  import Brew from './ui/Brew.svelte';
  import Cups from './ui/Cups.svelte';
  import Freddo from './ui/Freddo.svelte';
  import Greek from './ui/Greek.svelte';
  import Guide from './ui/Guide.svelte';
  import Received from './ui/Received.svelte';
  import Senses from './ui/Senses.svelte';
  import Setup from './ui/Setup.svelte';

  const views: Record<Tab, Component> = { brew: Brew, freddo: Freddo, greek: Greek, beans: Beans, guide: Guide, cups: Cups, taste: Senses, setup: Setup };
  /** Each entry in the navigation, with the views that belong to it */
  const tabs = [['brew', 'freddo', 'greek'], ['beans'], ['guide', 'cups', 'taste'], ['setup']] as const;
  const t = $derived(i18n.t);
  const View = $derived(views[app.tab]);
  const full = $derived(app.tab === 'freddo' || app.tab === 'greek' || ((app.tab === 'brew' || app.tab === 'cups') && !!app.bean));
  let updateReady = $state(false);
  const update = registerSW({ onNeedRefresh: () => (updateReady = true) });
</script>

{#if !full}<Background />{/if}
<main class={{ full }}><View /></main>
{#if !app.stored}<div class="warn" role="alert">{t.notStored} <button onclick={() => (app.stored = true)}>{t.close}</button></div>{/if}
{#if app.shared}<Received shared={app.shared} />{/if}
{#if updateReady && !app.brewing}
  <button class="btn update" onclick={() => update(true)}>{t.update}</button>
{/if}
<nav aria-label={t.nav.main} class={{ away: app.brewing }} inert={app.brewing}>
  {#each tabs as group (group[0])}
    <a href="#{group[0]}" aria-current={(group as readonly Tab[]).includes(app.tab) ? 'page' : undefined}>{t.nav[group[0]]}</a>
  {/each}
</nav>

<style>
  main { width: min(100%, 32rem); margin-inline: auto; padding: calc(1.25rem + env(safe-area-inset-top)) 1.25rem calc(6rem + env(safe-area-inset-bottom)); }
  main.full { width: 100%; padding: 0; }
  nav {
    position: fixed; z-index: 1; bottom: calc(0.75rem + env(safe-area-inset-bottom)); left: 50%; translate: -50%; display: flex; padding: 0.3rem; border-radius: 99rem;
    background: light-dark(#ffffffd9, #1b3239e6); backdrop-filter: blur(20px); -webkit-backdrop-filter: blur(20px); box-shadow: 0 6px 24px #0002; transition: translate 0.5s; view-transition-name: nav;
  }
  nav.away { translate: -50% 8rem; }
  a { display: grid; place-items: center; min-height: 2.75rem; padding-inline: clamp(0.7rem, 3.4vw, 1.1rem); font-size: clamp(0.9rem, 4vw, 1rem); white-space: nowrap; border-radius: 99rem; font-weight: 650; color: inherit; text-decoration: none; }
  a[aria-current] { background: var(--ink); color: var(--bg); }
  .warn { position: fixed; z-index: 2; inset: calc(0.5rem + env(safe-area-inset-top)) 0.75rem auto; max-width: 32rem; margin-inline: auto; padding: 0.7rem 1rem; border-radius: 1rem; background: var(--ink); color: var(--bg); }
  .warn button { min-height: 2.75rem; border: 0; padding: 0 0.4rem; background: none; font-weight: 700; text-decoration: underline; }
  .update { position: fixed; z-index: 2; bottom: calc(5rem + env(safe-area-inset-bottom)); left: 50%; translate: -50%; white-space: nowrap; box-shadow: 0 6px 24px #0003; }
</style>
