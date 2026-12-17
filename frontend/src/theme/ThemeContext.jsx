import { createContext, useContext, useEffect, useState } from 'react';

const ThemeContext = createContext(null);
const STORAGE_KEY = 'stockflow.theme';
const valid = value => ['light', 'dark', 'system'].includes(value);

function readPreference() {
  try {
    const saved = localStorage.getItem(STORAGE_KEY);
    return valid(saved) ? saved : 'system';
  } catch { return 'system'; }
}

function applyTheme(preference) {
  const dark = preference === 'dark' ||
    (preference === 'system' && window.matchMedia('(prefers-color-scheme: dark)').matches);
  document.documentElement.dataset.bsTheme = dark ? 'dark' : 'light';
  document.documentElement.style.colorScheme = dark ? 'dark' : 'light';
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', dark ? '#090909' : '#fffefa');
}

// Apply the saved appearance before React renders the first page.
applyTheme(readPreference());

export function ThemeProvider({ children }) {
  const [theme, setTheme] = useState(readPreference);
  useEffect(() => {
    applyTheme(theme);
    const media = window.matchMedia('(prefers-color-scheme: dark)');
    const update = () => applyTheme(theme);
    media.addEventListener('change', update);
    return () => media.removeEventListener('change', update);
  }, [theme]);
  useEffect(() => {
    const sync = event => {
      if (event.key === STORAGE_KEY || event.key === null) setTheme(readPreference());
    };
    window.addEventListener('storage', sync);
    return () => window.removeEventListener('storage', sync);
  }, []);
  function chooseTheme(value) {
    if (!valid(value)) return;
    setTheme(value);
    applyTheme(value);
    try { localStorage.setItem(STORAGE_KEY, value); } catch { /* Keep the choice for this session. */ }
  }
  return <ThemeContext.Provider value={{ theme, chooseTheme }}>{children}</ThemeContext.Provider>;
}

export const useTheme = () => useContext(ThemeContext);
