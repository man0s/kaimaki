<script lang="ts">
  import shader from '../gl/background.frag?raw';
  import { paint } from '../gl/gl';
  import { isDark } from '../lib/theme.svelte';

  const draw = paint(shader, () => ({
    base: isDark() ? [0.118, 0.086, 0.067] : [0.933, 0.949, 0.945],
    warm: isDark() ? [0.17, 0.125, 0.085] : [0.82, 0.9, 0.9],
  }), 0.35);
</script>

<canvas {@attach draw} aria-hidden="true"></canvas>

<style>
  canvas { position: fixed; inset: 0; z-index: -1; width: 100%; height: 100%; pointer-events: none; }
</style>
