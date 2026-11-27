import { useEffect, useState } from 'react';

// Validated palette (see dataviz skill references/palette.md) - swap these for a
// brand palette later; keep the light/dark pairing and run the validator again.
const LIGHT = {
  surface: '#ffffff',
  textPrimary: '#0b0b0b',
  textSecondary: '#52514e',
  textMuted: '#898781',
  gridline: '#e5e7eb',
  baseline: '#d1d5db',
  sequential: 'var(--primary)',
  categorical: ['#2a78d6', '#1baf7a', '#eda100', '#008300', '#4a3aa7', '#e34948', '#e87ba4', '#eb6834'],
  good: '#0ca30c',
  warning: '#fab219',
  critical: '#d03b3b',
};

const DARK = {
  surface: '#1e293b',
  textPrimary: '#ffffff',
  textSecondary: '#c3c2b7',
  textMuted: '#898781',
  gridline: '#334155',
  baseline: '#475569',
  sequential: 'var(--primary)',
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
