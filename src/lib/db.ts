import { openDB, type DBSchema } from 'idb';
import type { Bean, Shot } from '../core/types';
import { upgradeSettings, type Settings, type StoredSettings } from './settings';

interface Schema extends DBSchema {
  beans: { key: string; value: Bean };
  shots: { key: string; value: Shot };
  settings: { key: 'settings'; value: StoredSettings };
}

const connect = () =>
  openDB<Schema>('kaimaki', 1, {
    upgrade(d) {
      d.createObjectStore('beans', { keyPath: 'id' });
      d.createObjectStore('shots', { keyPath: 'id' });
      d.createObjectStore('settings');
    },
  });
let db: ReturnType<typeof connect> | undefined;
// Opened on first use, inside a promise, because it throws where the browser blocks storage.
const open = async () => (db ??= connect());

export async function readAll() {
  const d = await open();
  const [beans, shots, settings] = await Promise.all([d.getAll('beans'), d.getAll('shots'), d.get('settings', 'settings')]);
  return { beans, shots, settings: settings && upgradeSettings(settings) };
}

export const putSettings = async (value: Settings) => (await open()).put('settings', value, 'settings');

export async function putMany(beans: Bean[], shots: Shot[], settings?: Settings) {
  const tx = (await open()).transaction(['beans', 'shots', 'settings'], 'readwrite');
  for (const b of beans) tx.objectStore('beans').put(b);
  for (const s of shots) tx.objectStore('shots').put(s);
  if (settings) tx.objectStore('settings').put(settings, 'settings');
  await tx.done;
}

export async function removeMany(beanIds: string[], shotIds: string[]) {
  const tx = (await open()).transaction(['beans', 'shots'], 'readwrite');
  for (const id of beanIds) tx.objectStore('beans').delete(id);
  for (const id of shotIds) tx.objectStore('shots').delete(id);
  await tx.done;
}
