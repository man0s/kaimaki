<script lang="ts">
  import type { Gear } from '../core/types';
  import { BackupError, parseBackup } from '../lib/backup';
  import { i18n, LANGUAGES } from '../lib/i18n.svelte';
  import { install } from '../lib/install.svelte';
  import { app } from '../lib/store.svelte';
  import { theme } from '../lib/theme.svelte';
  import Logo from './Logo.svelte';
  import Stepper from './Stepper.svelte';

  const t = $derived(i18n.t);
  let message = $state('');
  const gear = $derived(app.settings.gear);
  const set = (change: Partial<Gear>) => app.saveSettings({ gear: { ...gear, ...change } });

  function download() {
    const url = URL.createObjectURL(new Blob([JSON.stringify(app.backup(), null, 2)], { type: 'application/json' }));
    const a = Object.assign(document.createElement('a'), { href: url, download: `kaimaki-${new Date().toISOString().slice(0, 10)}.json` });
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  async function upload(e: Event & { currentTarget: HTMLInputElement }) {
    const input = e.currentTarget;
    const file = input.files?.[0];
    if (!file) return;
    try {
      const backup = parseBackup(await file.text());
      await app.restore(backup);
      message = t.setup.imported(backup.beans.length, backup.shots.length);
    } catch (error) {
      message = error instanceof BackupError ? t.setup[error.reason] : t.setup.failed;
    }
    input.value = '';
  }
</script>

<div class="stack">
  <h1>{t.setup.title}</h1>
  <h2>{t.setup.language}</h2>
  <div class="choice" role="radiogroup" aria-label={t.setup.language}>
    {#each LANGUAGES as [lang, name] (lang)}
      <label {lang}><input type="radio" name="lang" value={lang} checked={i18n.lang === lang} onchange={() => i18n.set(lang)} />{name}</label>
    {/each}
  </div>
  <h2>{t.setup.look}</h2>
  <div class="choice" role="radiogroup" aria-label={t.setup.look}>
    {#each [['auto', t.setup.auto], ['light', t.setup.light], ['dark', t.setup.dark]] as const as [value, label] (value)}
      <label><input type="radio" name="theme" {value} checked={theme.value === value} onchange={() => theme.set(value)} />{label}</label>
    {/each}
  </div>
  <h2>{t.grinder}</h2>
  <fieldset class="choice">
    <legend>{t.setup.finer}</legend>
    <label><input type="radio" name="finer" checked={gear.finer === 'lower'} onchange={() => set({ finer: 'lower' })} />{t.setup.down}</label>
    <label><input type="radio" name="finer" checked={gear.finer === 'higher'} onchange={() => set({ finer: 'higher' })} />{t.setup.up}</label>
  </fieldset>
  <div class="pair">
    <Stepper label={t.setup.step} value={gear.grindStep} step={0.1} min={0.1} max={10} onchange={(grindStep) => set({ grindStep })} />
    <Stepper label={t.setup.dose} value={app.settings.dose} step={0.5} min={5} max={30} unit="g" onchange={(dose) => app.saveSettings({ dose })} />
  </div>
  <h2>{t.setup.machine}</h2>
  <label class="check"><input type="checkbox" checked={gear.hasTemp} onchange={(e) => set({ hasTemp: e.currentTarget.checked })} /> {t.setup.canHeat}</label>
  {#if install.ready || install.manual}
    <h2>{t.setup.app}</h2>
    {#if install.ready}<div class="row"><button class="btn" onclick={() => install.ask()}>{t.setup.install}</button></div>
    {:else}<p>{t.setup.installIos}</p>{/if}
  {/if}
  <h2>{t.setup.data}</h2>
  <p class="muted">{t.setup.local}</p>
  <div class="row">
    <button class="btn" onclick={download}>{t.setup.backup}</button>
    <label class="btn file">{t.setup.restore}<input class="hidden" type="file" accept="application/json,.json" onchange={upload} /></label>
  </div>
  <p role="status">{message}</p>
  <Logo />
  <p class="muted">{t.setup.about}</p>
  <p><a href="https://github.com/man0s/kaimaki">{t.setup.source}</a></p>
</div>

<style>
  a { color: var(--accent); }
  .pair { display: grid; grid-template-columns: 1fr 1fr; gap: 1px; background: var(--line); border: 1px solid var(--line); border-radius: var(--radius); overflow: hidden; }
  .check { display: flex; gap: 0.6rem; align-items: center; min-height: 2.75rem; }
  .check input { width: 1.25rem; height: 1.25rem; accent-color: var(--accent); }
  .file { display: grid; place-items: center; cursor: pointer; }
  .file:has(:focus-visible) { outline: 3px solid var(--accent); outline-offset: 2px; }
</style>
