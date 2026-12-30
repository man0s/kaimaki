<script lang="ts">
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';
  import type { Shared } from '../lib/share';
  import Sheet from './Sheet.svelte';

  let { shared }: { shared: Shared | 'damaged' } = $props();
  const t = $derived(i18n.t);
  const close = () => (app.shared = null);
</script>

<Sheet label={t.share.received} onclose={close}>
  {#if shared === 'damaged'}
    <h1>{t.share.broken}</h1>
    <p>{t.share.brokenText}</p>
    <button class="btn primary" onclick={close}>{t.close}</button>
  {:else}
    <p class="muted">{t.share.received}</p>
    <h1>{shared.name}</h1>
    <p>{t.roasted[shared.roast]}. {t.share.recipe(shared.recipe.dose, shared.recipe.yield, shared.time)}</p>
    {#if shared.recipe.grind !== null}<p class="muted">{t.share.theirs(`${shared.recipe.grind}${shared.grinder ? ` (${shared.grinder})` : ''}`)}</p>{/if}
    <button class="btn primary" onclick={async () => { await app.addShared(shared); close(); }}>{t.share.add}</button>
    <button class="btn plain" onclick={close}>{t.share.no}</button>
  {/if}
</Sheet>
