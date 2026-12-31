/** Shot timer. Based on timestamps, so it stays right when the tab is throttled. */
export class Timer {
  running = $state(false);
  elapsed = $state(0);
  #start = 0;
  #frame = 0;
  #lock: WakeLockSentinel | null = null;

  start() {
    this.#start = performance.now();
    this.elapsed = 0;
    this.running = true;
    navigator.vibrate?.(15);
    document.addEventListener('visibilitychange', this.#keepAwake);
    void this.#keepAwake();
    const tick = () => {
      this.elapsed = (performance.now() - this.#start) / 1000;
      this.#frame = requestAnimationFrame(tick);
    };
    tick();
  }

  /** `quiet` when something else already says it is over: a second vibration would cut off the first. */
  stop(quiet = false) {
    if (!this.running) return;
    this.elapsed = (performance.now() - this.#start) / 1000;
    this.cancel();
    if (!quiet) navigator.vibrate?.([15, 40, 15]);
  }

  cancel() {
    this.running = false;
    cancelAnimationFrame(this.#frame);
    document.removeEventListener('visibilitychange', this.#keepAwake);
    void this.#lock?.release();
    this.#lock = null;
  }

  // The system drops the lock whenever the page is hidden, so take it again on return.
  #keepAwake = async () => {
    if (document.visibilityState !== 'visible') return;
    const lock = await navigator.wakeLock?.request('screen').catch(() => null);
    if (!lock) return;
    if (this.running) this.#lock = lock;
    else void lock.release();
  };
}
