import frother from '../sound/frother.m4a?url';
import machine from '../sound/machine.m4a?url';

let audio: AudioContext | null = null;

/** Browsers allow sound only after a tap, so call this from the start button. */
export function allowSound() {
  audio ??= new AudioContext();
  void audio.resume();
}

/** A real machine: its start, a steady part that can go on for ever, and the switch at the end. In seconds. */
const TAPE = { loop: 14.04, loopEnd: 17.973, off: 18.013 };
let tape: Promise<AudioBuffer> | null = null;

/** Plays the machine for as long as the shot runs. Returns the way to stop it. */
export function machineSound(pre = 0): () => void {
  if (!audio) return () => {};
  const ctx = audio;
  tape ??= fetch(machine).then((r) => r.arrayBuffer()).then((data) => ctx.decodeAudioData(data));
  let stop = () => {};
  let over = false;
  tape.then((buffer) => {
    if (over) return;
    const play = (offset: number, loud: number) => {
      const source = ctx.createBufferSource();
      const gain = ctx.createGain();
      source.buffer = buffer;
      gain.gain.value = loud;
      source.connect(gain).connect(ctx.destination);
      source.start(0, offset);
      return { source, gain: gain.gain };
    };
    const at = ctx.currentTime;
    const run = play(0, pre ? 0.25 : 0.5);
    run.source.loop = true;
    run.source.loopStart = TAPE.loop;
    run.source.loopEnd = TAPE.loopEnd;
    // Gentler while it only wets the coffee
    if (pre) run.gain.setTargetAtTime(0.5, at + pre, 0.4);
    stop = () => {
      run.gain.cancelScheduledValues(ctx.currentTime);
      run.gain.setTargetAtTime(0, ctx.currentTime, 0.015);
      run.source.stop(ctx.currentTime + 0.1);
      play(TAPE.off, 0.5);
    };
  }).catch(() => {
    tape = null; // Not worth stopping a shot for. It tries again next time.
  });
  return () => {
    if (over) return;
    over = true;
    stop();
  };
}

/**
 * Where the two loops of the frother start, and how long they are. In seconds.
 * Each goes on for a moment on both sides, so it does not matter if a decoder moves everything a little.
 */
const FROTHER = { ice: 0.06, plain: 4.18, length: 4 };
let whisk: Promise<AudioBuffer> | null = null;

/** Plays a hand frother, with or without ice in the cup. Returns the way to stop it. */
export function frotherSound(ice: boolean): () => void {
  if (!audio) return () => {};
  const ctx = audio;
  whisk ??= fetch(frother).then((r) => r.arrayBuffer()).then((data) => ctx.decodeAudioData(data));
  let stop = () => {};
  let over = false;
  whisk.then((buffer) => {
    if (over) return;
    const source = ctx.createBufferSource();
    const gain = ctx.createGain();
    const at = ctx.currentTime;
    source.buffer = buffer;
    source.loop = true;
    source.loopStart = ice ? FROTHER.ice : FROTHER.plain;
    source.loopEnd = source.loopStart + FROTHER.length;
    gain.gain.setValueAtTime(0, at);
    gain.gain.setTargetAtTime(0.7, at, 0.08);
    source.connect(gain).connect(ctx.destination);
    source.start(at, source.loopStart);
    stop = () => {
      const now = ctx.currentTime;
      gain.gain.cancelScheduledValues(now);
      gain.gain.setTargetAtTime(0, now, 0.1);
      source.stop(now + 0.7);
    };
  }).catch(() => {
    whisk = null; // As above
  });
  return () => {
    if (over) return;
    over = true;
    stop();
  };
}

/** A light tap you feel through the phone. Android only: iPhones do not let web apps do this. */
export const buzz = () => void navigator.vibrate?.([60, 80, 60]);

/** Soft bell notes, for when both hands are busy. */
export function chime(notes = 1) {
  navigator.vibrate?.(Array.from({ length: notes * 2 - 1 }, (_, i) => (i % 2 ? 90 : 160)));
  if (audio?.state !== 'running') return;
  for (let i = 0; i < notes; i++) {
    const at = audio.currentTime + i * 0.24;
    for (const [pitch, loud] of [[880, 0.3], [1760, 0.09]] as const) {
      const tone = audio.createOscillator();
      const gain = audio.createGain();
      tone.frequency.value = pitch * (i ? 1.26 : 1);
      gain.gain.setValueAtTime(0, at);
      gain.gain.linearRampToValueAtTime(loud, at + 0.01);
      gain.gain.exponentialRampToValueAtTime(0.001, at + 0.7);
      tone.connect(gain).connect(audio.destination);
      tone.start(at);
      tone.stop(at + 0.75);
    }
  }
}
