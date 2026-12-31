import type { Timer } from '../lib/timer.svelte';
import { bar, type Camera, type Slosh } from './bar';
import { calm, paint } from './gl';
import glass from './glass.frag?raw';
import portafilter from './portafilter.glsl?raw';
import room from './room.glsl?raw';

const FULL = 0.05;
const EMPTY = -0.67;
// Water needs a few seconds to soak the puck before the first drops fall. Beads show on the basket a little earlier.
const SOAK = 5;
const SWAP = 0.8; // seconds to change cups

interface Options {
  timer: Timer;
  slosh: Slosh;
  /** The usual shortest and longest time for this roast */
  time: () => readonly [number, number];
  /** Seconds of pre-infusion, before the pump gives full pressure */
  pre?: () => number;
  camera: () => Camera;
  /** Times at which a new cup slides in */
  swaps?: () => readonly number[];
}

/** The espresso scene: a bottomless portafilter pouring into a glass, driven by the shot timer. */
export function pourScene({ timer, slosh, time, pre = () => 0, camera: goal, swaps = () => [] }: Options) {
  let level = swaps().length ? EMPTY : FULL, pour = 0, wet = 0, machine = 0, blond = 0.6, cup = 0, swap = 1;
  let camera: Camera | null = null;
  return paint(room + portafilter + glass, (dt) => {
    const on = timer.running;
    const near = (value: number, to: number, speed: number) => value + (to - value) * (1 - Math.exp(-speed * dt));
    const [min, max] = time();
    const elapsed = Math.max(0, timer.elapsed - pre());
    const cuts = swaps();
    const run = Math.max(0, elapsed - SOAK);

    let slide = 0;
    let target = Math.min(0.5, EMPTY + (FULL - EMPTY) * Math.pow(run / ((min + max) / 2 - SOAK), 0.72));
    if (cuts.length) {
      const now = on ? cuts.filter((t) => t <= timer.elapsed).length : timer.elapsed ? cup : 0;
      if (now !== cup) {
        cup = now;
        swap = now && !calm.matches ? 0 : 1;
        if (swap) level = EMPTY;
      }
      if (swap < 1) {
        const before = swap;
        swap = Math.min(1, swap + dt / SWAP);
        if (before < 0.5 && swap >= 0.5) level = EMPTY;
        const t = swap < 0.5 ? swap * 2 : 2 - swap * 2;
        slide = 2.8 * t * t * (swap < 0.5 ? 1 : -1);
      }
      const from = cup ? cuts[cup - 1]! : SOAK + pre();
      target = swap < 0.5 ? level : EMPTY + 0.45 * Math.pow(Math.max(0, timer.elapsed - from) / 9, 0.72);
      if (!on) target = timer.elapsed ? level : EMPTY;
    } else if (!on) target = FULL;

    level = near(level, target, on ? 7 : 2.5);
    pour = near(pour, on ? Math.min(1, run / 3) : 0, 6);
    wet = on ? Math.max(0, Math.min(1, (elapsed - 1.8) / 4.2)) : near(wet, 0, 6);
    machine = near(machine, on ? 1 : 0, 5);
    blond = near(blond, on ? Math.min(1, run / (max * 1.1 - SOAK)) : 0.6, 4);
    const to = goal();
    camera ??= { ...to };
    for (const key of ['zoom', 'lift', 'shift', 'view'] as const) camera[key] = near(camera[key], to[key], on ? 2.8 : 6);
    return { ...camera, tilt: slosh.step(dt), level, slide, mark: cuts.length ? -2 : FULL, heat: cuts.length && !on ? 0 : 0.75, clear: 0, pour, wet, machine, blond, ...bar() };
  }, 0.75);
}
