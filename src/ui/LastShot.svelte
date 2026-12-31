<script lang="ts">
  import type { Shot } from '../core/types';
  import { tasteWords } from '../lib/describe';
  import { i18n } from '../lib/i18n.svelte';

  /** One line about the last shot. Not tasted yet? Then it asks. */
  let { shot, onrate }: { shot: Shot; onrate: () => void } = $props();
  const t = $derived(i18n.t);
  const taste = $derived(shot.flags.includes('both') ? t.flags.both : shot.taste ? tasteWords(shot.taste) : '');
</script>

{#snippet text()}{t.brew.last}: <bdi>{Math.round(shot.time)} s</bdi>{/snippet}
{#if taste}<a href="#beans"><span>{@render text()},&#32;<b>{taste.toLocaleLowerCase(i18n.lang)}</b></span></a>
{:else}<button onclick={onrate}><span>{@render text()}.&#32;<b>{t.review.title}</b></span></button>{/if}

<style>
  a, button { display: grid; place-items: center; min-height: 2.75rem; padding: 0.3rem 0; border: 0; background: none; color: inherit; font-size: 0.95rem; line-height: 1.35; text-align: center; text-decoration: none; }
  b { color: var(--accent); }
</style>
