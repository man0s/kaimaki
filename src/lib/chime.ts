let audio: AudioContext | null = null;

/** Browsers allow sound only after a tap, so call this from the start button. */
export function allowSound() {
  audio ??= new AudioContext();
  void audio.resume();
}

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
