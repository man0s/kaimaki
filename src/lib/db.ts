import { openDB, type DBSchema } from 'idb';
import type { Bean, Gear, Shot } from '../core/types';

export interface Settings {
  gear: Gear;
  dose: number;
  activeBeanId: string | null;
  /** Seconds until the foam last rose, by number of cups */
  rises?: Record<number, number>;
  /** Cups named correctly out of three in the last blind tasting */
  palate?: number;
}

interface Schema extends DBSchema {
  beans: { key: string; value: Bean };
  shots: { key: string; value: Shot };
  settings: { key: 'settings'; value: Settings };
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
  return { beans, shots, settings };
}

export const putSettings = async (value: Settings) => (await open()).put('settings', value, 'settings');

export async function putMany(beans: Bean[], shots: Shot[]) {
  const tx = (await open()).transaction(['beans', 'shots'], 'readwrite');
  for (const b of beans) tx.objectStore('beans').put(b);
  for (const s of shots) tx.objectStore('shots').put(s);
  await tx.done;
}

export async function removeMany(beanIds: string[], shotIds: string[]) {
  const tx = (await open()).transaction(['beans', 'shots'], 'readwrite');
  for (const id of beanIds) tx.objectStore('beans').delete(id);
  for (const id of shotIds) tx.objectStore('shots').delete(id);
  await tx.done;
}
