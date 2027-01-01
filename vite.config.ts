import { svelte } from '@sveltejs/vite-plugin-svelte';
import { defineConfig, type Plugin } from 'vite';
import { VitePWA } from 'vite-plugin-pwa';
import { readFileSync } from 'node:fs';

/** Ships the shaders without their comments and indentation. */
const slimShaders: Plugin = {
  name: 'slim-shaders', apply: 'build', enforce: 'pre',
  load(id) {
    const [file, query] = id.split('?');
    if (query !== 'raw' || !/\.(frag|glsl)$/.test(file!)) return;
    const text = readFileSync(file!, 'utf8').replace(/\/\/.*$/gm, '').replace(/^\s+|[ \t]+$/gm, '').replace(/\n{2,}/g, '\n');
    return `export default ${JSON.stringify(text)}`;
  },
};

export default defineConfig({
  base: '/kaimaki/',
  plugins: [
    slimShaders,
    svelte(),
    VitePWA({
      // "prompt", not "autoUpdate": a new version must never reload the page mid-shot.
      registerType: 'prompt',
      workbox: { globPatterns: ['**/*.{js,css,html,svg,png,woff2,m4a}'], globIgnores: ['og.png', 'screens/**'] },
      manifest: {
        name: 'Kaimaki: Better espresso, less depresso',
        short_name: 'Kaimaki',
        description: 'Dial in your espresso by taste, one change at a time. Plus freddo and Greek coffee.',
        id: '/kaimaki/',
        display: 'standalone',
        theme_color: '#1e1611',
        background_color: '#1e1611',
        categories: ['food', 'lifestyle'],
        shortcuts: [
          { name: 'Espresso', url: '#brew' },
          { name: 'Freddo', url: '#freddo' },
          { name: 'Greek coffee', url: '#greek' },
        ],
        screenshots: [
          ...['espresso', 'freddo', 'greek', 'advice'].map((name) => ({ src: `screens/${name}.png`, sizes: '780x1688', type: 'image/png', form_factor: 'narrow' as const })),
          { src: 'screens/wide.png', sizes: '1280x800', type: 'image/png', form_factor: 'wide' as const },
        ],
        icons: [
          { src: 'icon-192.png', sizes: '192x192', type: 'image/png' },
          { src: 'icon-512.png', sizes: '512x512', type: 'image/png' },
          { src: 'icon-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
          { src: 'icon-mono.svg', sizes: 'any', type: 'image/svg+xml', purpose: 'monochrome' },
        ],
      },
    }),
  ],
});
