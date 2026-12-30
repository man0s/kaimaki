<script lang="ts">
  import { encode } from 'uqr';
  import { toLink, type Shared } from '../lib/share';
  import { i18n } from '../lib/i18n.svelte';
  import Sheet from './Sheet.svelte';

  let { shared, onclose }: { shared: Shared; onclose: () => void } = $props();
  const t = $derived(i18n.t);
  const link = $derived(toLink(shared, location.origin + location.pathname));
  const code = $derived(encode(link, { border: 3 }));
  const path = $derived(code.data.flatMap((row, y) => row.flatMap((on, x) => (on ? [`M${x} ${y}h1v1h-1z`] : []))).join(''));
  let copied = $state(false);

  async function send() {
    try {
      if (navigator.share) await navigator.share({ title: `Kaimaki: ${shared.name}`, url: link });
      else {
        await navigator.clipboard.writeText(link);
        copied = true;
      }
    } catch {
      // Closing the share menu lands here too. The link below is always there to copy by hand.
    }
  }
</script>

<Sheet label={t.share.title} {onclose}>
  <h1>{t.share.title}</h1>
  <p>{shared.name}: {t.share.recipe(shared.recipe.dose, shared.recipe.yield, shared.time)}</p>
  <svg viewBox="0 0 {code.size} {code.size}" role="img" aria-label={t.share.code}><rect width="100%" height="100%" fill="#fff" /><path d={path} fill="#0b1b20" /></svg>
  <p class="muted">{t.share.scan}</p>
  <label class="field">{t.share.link}<input readonly value={link} onfocus={(e) => e.currentTarget.select()} /></label>
  <button class="btn primary" onclick={send}>{copied ? t.share.copied : t.share.send}</button>
  <button class="btn plain" onclick={onclose}>{t.close}</button>
</Sheet>

<style>
  svg { width: min(100%, 17rem); margin-inline: auto; border-radius: 1rem; shape-rendering: crispEdges; }
</style>
