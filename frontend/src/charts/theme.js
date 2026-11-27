import { useEffect, useState } from 'react';

// Validated palette (see dataviz skill references/palette.md) - swap these for a
// brand palette later; keep the light/dark pairing and run the validator again.
const LIGHT = {
  surface: '#fcfcfb',
  textPrimary: '#0b0b0b',
  textSecondary: '#52514e',
  textMuted: '#898781',
  gridline: '#e1e0d9',
  baseline: '#c3c2b7',
  sequential: '#2a78d6',
  categorical: ['#2a78d6', '#1baf7a', '#eda100', '#008300', '#4a3aa7', '#e34948', '#e87ba4', '#eb6834'],
  good: '#0ca30c',
  warning: '#fab219',
  critical: '#d03b3b',
};

const DARK = {
  surface: '#1a1a19',
  textPrimary: '#ffffff',
  textSecondary: '#c3c2b7',
  textMuted: '#898781',
  gridline: '#2c2c2a',
  baseline: '#383835',
  sequential: '#3987e5',
  categorical: ['#3987e5', '#199e70', '#c98500', '#008300', '#9085e9', '#e66767', '#d55181', '#d95926'],
  good: '#0ca30c',
  warning: '#fab219',
  critical: '#d03b3b',
};

function isDarkNow() {
  const t = document.documentElement.getAttribute('data-theme');
  return t ? t === 'dark' : window.matchMedia('(prefers-color-scheme: dark)').matches;
}

export function useChartColors() {
  const [dark, setDark] = useState(isDarkNow);

  useEffect(() => {
    // Follow the manual theme toggle (data-theme on <html>), not just the OS setting.
    const obs = new MutationObserver(() => setDark(isDarkNow()));
    obs.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });
    return () => obs.disconnect();
  }, []);

  return dark ? DARK : LIGHT;
}
