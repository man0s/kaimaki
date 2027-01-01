import { isDark } from '../lib/theme.svelte';

const FREDDO = { deep: [0.118, 0.086, 0.067], glow: [0.45, 0.28, 0.11], accent: [0.914, 0.761, 0.478], day: 0 } as const;
const PORCELAIN = { deep: [0.933, 0.949, 0.945], glow: [0.812, 0.89, 0.886], accent: [0.043, 0.431, 0.471], day: 1 } as const;

/** Colours for the scenes with the glass: a dark bar at night, white porcelain by day. */
export const bar = () => (isDark() ? FREDDO : PORCELAIN);

const clamp = (v: number, most: number) => Math.max(-most, Math.min(most, v));

export interface Camera { zoom: number; lift: number; shift: number; view: number }

/** Coffee swinging in the glass: a damped spring on each axis. */
export class Slosh {
  #at = { x: 0, z: 0 };
  #speed = { x: 0, z: 0 };
  #rest = 0;

  /** Pushes the glass, in pixels of pointer movement. */
  push(dx: number, dy: number) {
    this.#speed.x += clamp(-dx * 0.05, 0.5);
    this.#speed.z += clamp(dy * 0.05, 0.5);
  }
  /** Keeps the surface level while the phone itself is tilted. */
  lean(sideways: number) {
    this.#rest = clamp(sideways, 0.3);
  }
  step(dt: number): [number, number] {
    for (const axis of ['x', 'z'] as const) {
      const rest = axis === 'x' ? this.#rest : 0;
      this.#speed[axis] += (-70 * (this.#at[axis] - rest) - 2.4 * this.#speed[axis]) * dt;
      this.#at[axis] = clamp(this.#at[axis] + this.#speed[axis] * dt, 0.36);
    }
    return [this.#at.x, this.#at.z];
  }
}
