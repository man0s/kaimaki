<script lang="ts">
  import type { Snippet } from 'svelte';

  let { label, onclose, children }: { label: string; onclose: () => void; children: Snippet } = $props();
</script>

<dialog aria-label={label} {@attach (el) => el.showModal()} onclose={onclose}>
  <div class="stack">{@render children()}</div>
</dialog>

<style>
  dialog {
    width: min(100%, 32rem); max-width: none; max-height: 94dvh; margin: auto auto 0; padding: 1.5rem 1.25rem calc(1.5rem + env(safe-area-inset-bottom));
    border: 0; border-radius: 1.75rem 1.75rem 0 0; background: light-dark(#eef2f1, #10232a); color: var(--ink); overflow-y: auto; overscroll-behavior: contain;
    transition: translate 0.45s var(--spring);
  }
  @starting-style { dialog[open] { translate: 0 100%; } }
  dialog::backdrop { background: #050d0fb3; }
  @media (min-width: 48rem) { dialog { margin: auto; border-radius: 1.75rem; } }
</style>
