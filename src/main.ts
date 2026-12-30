import '@fontsource-variable/manrope';
import { mount } from 'svelte';
import './app.css';
import App from './App.svelte';
import { app } from './lib/store.svelte';

await app.load();
mount(App, { target: document.getElementById('app')! });
