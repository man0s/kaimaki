import { el } from '../i18n/el';
import { en, type Messages } from '../i18n/en';

const WORDS = { en, el } satisfies Record<string, Messages>;
export type Lang = keyof typeof WORDS;
export const LANGUAGES: [Lang, string][] = [['en', 'English'], ['el', 'Ελληνικά']];

const KEY = 'kaimaki-lang';
const known = (lang: string | null | undefined): lang is Lang => !!lang && lang in WORDS;
const preferred = () => navigator.languages.map((l) => l.slice(0, 2)).find(known) ?? 'en';

class I18n {
  lang = $state<Lang>('en');
  t = $derived<Messages>(WORDS[this.lang]);

  constructor() {
    let saved: string | null = null;
    try {
      saved = localStorage.getItem(KEY);
    } catch {}
    this.#apply(known(saved) ? saved : preferred());
  }
  set(lang: Lang) {
    this.#apply(lang);
    try {
      localStorage.setItem(KEY, lang);
    } catch {}
  }
  #apply(lang: Lang) {
    this.lang = lang;
    document.documentElement.lang = lang;
    document.title = `Kaimaki: ${WORDS[lang].tagline}`;
  }
}
export const i18n = new I18n();
