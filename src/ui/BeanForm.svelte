<script lang="ts">
  import { untrack } from 'svelte';
  import { startRecipe } from '../core/roast';
  import type { Bean, Roast } from '../core/types';
  import { i18n } from '../lib/i18n.svelte';
  import { app } from '../lib/store.svelte';

  let { bean = null, ondone }: { bean?: Bean | null; ondone: () => void } = $props();
  const t = $derived(i18n.t);
  const id = $props.id();
  let name = $state(untrack(() => bean?.name ?? ''));
  let roast = $state<Roast>(untrack(() => bean?.roast ?? 'medium'));
  let roastedOn = $state(untrack(() => bean?.roastedOn ?? ''));

  const left = untrack(() => (bean ? app.left(bean)?.grams : undefined));
  let bag = $state<number | null | undefined>(left);

  async function save(e: SubmitEvent) {
    e.preventDefault();
    const details = { name: name.trim(), roast, roastedOn: roastedOn || null };
    // Only a new number starts a new count.
    const weighed = bag === left ? bean?.bag : bag ? { grams: bag, at: Date.now() } : undefined;
    if (bean) {
      const { bag: _, ...rest } = bean;
      await app.saveBean({ ...rest, ...details, ...(weighed && { bag: weighed }) });
    }
    else {
      const created: Bean = {
        id: crypto.randomUUID(),
        ...details,
        ...(weighed && { bag: weighed }),
        createdAt: Date.now(),
        // The grinder number carries over from the last beans: a better guess than none.
        next: { ...startRecipe(roast, app.settings.dose, app.gear), grind: app.bean?.next.grind ?? null },
      };
      await app.saveBean(created);
      await app.saveSettings({ activeBeanId: created.id });
    }
    ondone();
  }
</script>

<form class="stack" onsubmit={save}>
  <label class="field">{t.beans.name}
    <input bind:value={name} required maxlength="60" autocomplete="off" placeholder="El Salvador Pacamara" />
  </label>
  <fieldset class="choice">
    <legend>{t.beans.roast}</legend>
    {#each ['light', 'medium', 'dark'] as const as r (r)}
      <label><input type="radio" name="{id}-roast" value={r} bind:group={roast} />{t.roast[r]}</label>
    {/each}
  </fieldset>
  <label class="field">{t.beans.roastedOn}
    <input type="date" bind:value={roastedOn} />
  </label>
  <label class="field">{t.beans.bag}
    <input type="number" inputmode="decimal" min="0" max="5000" step="0.5" placeholder="250" bind:value={bag} />
  </label>
  <button class="btn primary">{bean ? t.beans.save : t.beans.add}</button>
</form>
