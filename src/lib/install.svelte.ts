/** Not in TypeScript's own types, because only Chromium browsers have it */
interface InstallEvent extends Event {
  prompt(): Promise<unknown>;
}
const installed = matchMedia('(display-mode: standalone)').matches || (navigator as { standalone?: boolean }).standalone === true;
const apple = /iPhone|iPad/.test(navigator.userAgent) || (/Macintosh/.test(navigator.userAgent) && navigator.maxTouchPoints > 1);

class Install {
  #event = $state.raw<InstallEvent | null>(null);
  ready = $derived(this.#event !== null);
  /** Safari has no install button to offer, so it needs directions instead */
  readonly manual = apple && !installed;

  constructor() {
    addEventListener('beforeinstallprompt', (e) => {
      e.preventDefault();
      this.#event = e as InstallEvent;
    });
    addEventListener('appinstalled', () => (this.#event = null));
  }
  async ask() {
    const event = this.#event;
    this.#event = null; // it works only once
    await event?.prompt();
  }
}
export const install = new Install();
