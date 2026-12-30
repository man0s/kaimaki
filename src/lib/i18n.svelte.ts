import { en, type Messages } from '../i18n/en';

/** English is built in. The others are loaded when needed, and kept for offline use by the service worker. */
const LOAD = {
  en: async () => en,
  el: async () => (await import('../i18n/el')).el,
  de: async () => (await import('../i18n/de')).de,
  es: async () => (await import('../i18n/es')).es,
  fr: async () => (await import('../i18n/fr')).fr,
  it: async () => (await import('../i18n/it')).it,
  ja: async () => (await import('../i18n/ja')).ja,
  ko: async () => (await import('../i18n/ko')).ko,
  nl: async () => (await import('../i18n/nl')).nl,
  pt: async () => (await import('../i18n/pt')).pt,
  tr: async () => (await import('../i18n/tr')).tr,
  zh: async () => (await import('../i18n/zh')).zh,
  pl: async () => (await import('../i18n/pl')).pl,
  ru: async () => (await import('../i18n/ru')).ru,
  sv: async () => (await import('../i18n/sv')).sv,
  ar: async () => (await import('../i18n/ar')).ar,
  uk: async () => (await import('../i18n/uk')).uk,
  ro: async () => (await import('../i18n/ro')).ro,
  id: async () => (await import('../i18n/id')).id,
  vi: async () => (await import('../i18n/vi')).vi,
} satisfies Record<string, () => Promise<Messages>>;
export type Lang = keyof typeof LOAD;
export const LANGUAGES: [Lang, string][] = [['en', 'English'], ['el', 'Ελληνικά'], ['de', 'Deutsch'], ['es', 'Español'], ['fr', 'Français'], ['it', 'Italiano'], ['nl', 'Nederlands'], ['pt', 'Português'], ['sv', 'Svenska'], ['pl', 'Polski'], ['ro', 'Română'], ['tr', 'Türkçe'], ['uk', 'Українська'], ['ru', 'Русский'], ['ar', 'العربية'], ['id', 'Indonesia'], ['vi', 'Tiếng Việt'], ['zh', '简体中文'], ['ja', '日本語'], ['ko', '한국어']];

const RIGHT_TO_LEFT: string[] = ['ar'];

const KEY = 'kaimaki-lang';
const known = (lang: string | null | undefined): lang is Lang => !!lang && Object.hasOwn(LOAD, lang);
const preferred = () => navigator.languages.map((l) => l.slice(0, 2)).find(known) ?? 'en';

class I18n {
  lang = $state<Lang>('en');
  t = $state.raw<Messages>(en);
  #wanted: Lang = 'en';

  /** Call before the first screen, so it never flashes in English. */
  async load() {
    let saved: string | null = null;
    try {
      saved = localStorage.getItem(KEY);
    } catch {}
    await this.#apply(known(saved) ? saved : preferred());
  }
  async set(lang: Lang) {
    if (!(await this.#apply(lang))) return;
    try {
      localStorage.setItem(KEY, lang);
    } catch {}
  }
  async #apply(lang: Lang): Promise<boolean> {
    this.#wanted = lang;
    try {
      const words = await LOAD[lang]();
      if (this.#wanted !== lang) return false; // another one was picked meanwhile
      this.t = words;
      this.lang = lang;
    } catch {
      return false; // no connection: stay with the current language
    }
    document.documentElement.lang = lang;
    document.documentElement.dir = RIGHT_TO_LEFT.includes(lang) ? 'rtl' : 'ltr';
    document.title = `Kaimaki: ${this.t.tagline}`;
    return true;
  }
}
export const i18n = new I18n();
