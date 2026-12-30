import { app } from './store.svelte';

/** Writes the journal to a file and remembers when. */
export function saveBackup() {
  const at = Date.now();
  const url = URL.createObjectURL(new Blob([JSON.stringify(app.backup(), null, 2)], { type: 'application/json' }));
  const a = Object.assign(document.createElement('a'), { href: url, download: `kaimaki-${new Date(at).toISOString().slice(0, 10)}.json` });
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
  void app.saveSettings({ backupAt: at });
}
