<script lang="ts">
  import { onDestroy } from 'svelte';
  import { GRIND_STEPS } from '../core/grinder';
  import { allowSound, machineSound } from '../lib/chime';
  import { BackupError, parseBackup } from '../lib/backup';
  import { i18n, LANGUAGES, type Lang } from '../lib/i18n.svelte';
  import { install } from '../lib/install.svelte';
  import { app } from '../lib/store.svelte';
  import { saveBackup } from '../lib/save';
  import { theme } from '../lib/theme.svelte';
  import Logo from './Logo.svelte';
  import Stepper from './Stepper.svelte';

  const t = $derived(i18n.t);
  let message = $state('');
  const gear = $derived(app.gear);
  const grinders = $derived(app.settings.grinders);
  const nameOf = (id: string) => {
    const i = grinders.findIndex((g) => g.id === id);
    return grinders[i]?.name || t.setup.nth(i + 1);
  };
  function removeGrinder() {
    if (confirm(t.setup.confirmGrinder(nameOf(app.grinder.id)))) void app.removeGrinder(app.grinder.id);
  }

  let quiet = () => {};
  /** Turning the sound on plays a little of it. */
  function hear(sound: boolean) {
    quiet();
    quiet = () => {};
    void app.saveSettings({ sound });
    if (!sound) return;
    allowSound();
    const stop = machineSound();
    const timer = setTimeout(stop, 3000);
    quiet = () => (clearTimeout(timer), stop());
  }
  onDestroy(() => quiet());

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
  <label class="field">{t.setup.language}
    <select value={i18n.lang} onchange={async ({ currentTarget: select }) => { await i18n.set(select.value as Lang); select.value = i18n.lang; }}>
      {#each LANGUAGES as [lang, name] (lang)}<option value={lang} {lang}>{name}</option>{/each}
    </select>
  </label>
  <h2>{t.setup.look}</h2>
  <div class="choice" role="radiogroup" aria-label={t.setup.look}>
    {#each [['auto', t.setup.auto], ['light', t.setup.light], ['dark', t.setup.dark]] as const as [value, label] (value)}
      <label><input type="radio" name="theme" {value} checked={theme.value === value} onchange={() => theme.set(value)} />{label}</label>
    {/each}
  </div>
  <h2>{t.grinder}</h2>
  {#if grinders.length > 1}
    <div class="choice" role="radiogroup" aria-label={t.grinder}>
      {#each grinders as g (g.id)}
        <label><input type="radio" name="grinder" value={g.id} checked={g.id === app.grinder.id} onchange={() => app.useGrinder(g.id)} />{nameOf(g.id)}</label>
      {/each}
    </div>
    <label class="field">{t.setup.grinderName}
      <input value={app.grinder.name} maxlength="30" autocomplete="off" placeholder={nameOf(app.grinder.id)} onchange={(e) => app.setGrinder({ name: e.currentTarget.value.trim() })} />
    </label>
  {/if}
  <fieldset class="choice">
    <legend>{t.setup.finer}</legend>
    <label><input type="radio" name="finer" checked={gear.finer === 'lower'} onchange={() => app.setGrinder({ finer: 'lower' })} />{t.setup.down}</label>
    <label><input type="radio" name="finer" checked={gear.finer === 'higher'} onchange={() => app.setGrinder({ finer: 'higher' })} />{t.setup.up}</label>
  </fieldset>
  <div class="pair">
    <Stepper label={t.setup.step} value={gear.grindStep} step={0.1} choices={GRIND_STEPS} min={0.05} max={10} onchange={(grindStep) => app.setGrinder({ grindStep })} />
    <Stepper label={t.setup.dose} value={app.settings.dose} step={0.5} min={5} max={30} unit="g" onchange={(dose) => app.saveSettings({ dose })} />
  </div>
  <div class="row">
    <button class="btn" onclick={() => app.addGrinder()}>{t.setup.addGrinder}</button>
    {#if grinders.length > 1}<button class="btn plain" onclick={removeGrinder}>{t.setup.removeGrinder}</button>{/if}
  </div>
  <h2>{t.setup.machine}</h2>
  <label class="check"><input type="checkbox" checked={gear.hasTemp} onchange={(e) => app.saveSettings({ hasTemp: e.currentTarget.checked })} /> {t.setup.canHeat}</label>
  <label class="check"><input type="checkbox" checked={app.settings.sound ?? false} onchange={(e) => hear(e.currentTarget.checked)} /> {t.setup.sound}</label>
  <div class="pre"><Stepper row label={t.setup.pre} value={app.pre} step={1} min={0} max={30} unit="s" onchange={(pre) => app.saveSettings({ pre })} /></div>
  <p class="muted">{t.setup.preText}</p>
  {#if install.ready || install.manual}
    <h2>{t.setup.app}</h2>
    {#if install.ready}<div class="row"><button class="btn" onclick={() => install.ask()}>{t.setup.install}</button></div>
    {:else}<p>{t.setup.installIos}</p>{/if}
  {/if}
  <h2>{t.setup.data}</h2>
  <p class="muted">{t.setup.local}</p>
  <div class="row">
    <button class="btn" onclick={saveBackup}>{t.setup.backup}</button>
    <label class="btn file">{t.setup.restore}<input class="hidden" type="file" accept="application/json,.json" onchange={upload} /></label>
  </div>
  <p role="status">{message}</p>
  <Logo />
  <p class="muted">{t.setup.about}</p>
  <p class="love">{#each t.setup.love.split('♥') as part, i (i)}{#if i}<span>♥</span>{/if}{part}{/each}</p>
  <p><a href="https://github.com/man0s/kaimaki">{t.setup.source}</a></p>
</div>

<style>
  .love { font-size: 1.1rem; font-weight: 650; }
  .love span { color: var(--accent); }
  a { color: var(--accent); }
  .pair { display: grid; grid-template-columns: 1fr 1fr; gap: 1px; background: var(--line); border: 1px solid var(--line); border-radius: var(--radius); overflow: hidden; }
  .check { display: flex; gap: 0.6rem; align-items: center; min-height: 2.75rem; }
  .check input { width: 1.25rem; height: 1.25rem; accent-color: var(--accent); }
  .file { display: grid; place-items: center; cursor: pointer; }
  .file:has(:focus-visible) { outline: 3px solid var(--accent); outline-offset: 2px; }
</style>
