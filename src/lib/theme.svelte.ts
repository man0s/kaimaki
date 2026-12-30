export type Theme = 'auto' | 'light' | 'dark';

const KEY = 'kaimaki-theme';
const system = matchMedia('(prefers-color-scheme: dark)');

// Reading or writing throws when the browser blocks storage.
const store = (work: () => void) => {
  try {
    work();
  } catch {}
};

/** index.html applies the saved choice before the first paint. This keeps it up to date after that. */
class ThemeChoice {
  value = $state<Theme>((document.documentElement.dataset.theme as Theme | undefined) ?? 'auto');

  set(theme: Theme) {
    this.value = theme;
    if (theme === 'auto') {
      delete document.documentElement.dataset.theme;
      store(() => localStorage.removeItem(KEY));
    } else {
      document.documentElement.dataset.theme = theme;
      store(() => localStorage.setItem(KEY, theme));
    }
    this.colorBar();
  }
  /** Paints the browser and status bar to match. */
  colorBar() {
    for (const meta of document.querySelectorAll<HTMLMetaElement>('meta[name=theme-color]')) meta.content = isDark() ? '#0b1b20' : '#eef2f1';
  }
}

export const theme = new ThemeChoice();
export const isDark = () => theme.value === 'dark' || (theme.value === 'auto' && system.matches);
system.addEventListener('change', () => theme.colorBar());
theme.colorBar();
