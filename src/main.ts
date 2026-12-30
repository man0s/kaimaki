import '@fontsource-variable/manrope';
import { mount } from 'svelte';
import './app.css';
import App from './App.svelte';
import { i18n } from './lib/i18n.svelte';
import { app } from './lib/store.svelte';

await Promise.all([i18n.load(), app.load()]);
mount(App, { target: document.getElementById('app')! });
