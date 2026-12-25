// Theme Engine supporting customizable color palettes and high-contrast rural daylight mode.
// Sets both --bg-base (used by index.css body/layout) and --bg-primary for full consistency.

export const THEMES = {
  default: {
    id: 'default',
    name: 'Classic Deep Navy',
    vars: {
      '--bg-base': '#0b1320',
      '--bg-primary': '#0b1320',
      '--bg-surface': '#111d30',
      '--bg-card': '#16253d',
      '--accent': '#3b82f6',
      '--accent-glow': 'rgba(59, 130, 246, 0.35)',
      '--text-primary': '#f1f5f9',
      '--text-secondary': '#cbd5e1',
      '--text-muted': '#94a3b8',
      '--border': '#1e3352'
    }
  },
  emerald: {
    id: 'emerald',
    name: 'Emerald Valley',
    vars: {
      '--bg-base': '#061a14',
      '--bg-primary': '#061a14',
      '--bg-surface': '#0b2920',
      '--bg-card': '#10382c',
      '--accent': '#10b981',
      '--accent-glow': 'rgba(16, 185, 129, 0.35)',
      '--text-primary': '#ecfdf5',
      '--text-secondary': '#d1fae5',
      '--text-muted': '#a7f3d0',
      '--border': '#134e3f'
    }
  },
  sunset: {
    id: 'sunset',
    name: 'Sunset Amber',
    vars: {
      '--bg-base': '#1c1308',
      '--bg-primary': '#1c1308',
      '--bg-surface': '#2b1d0c',
      '--bg-card': '#3b2812',
      '--accent': '#f59e0b',
      '--accent-glow': 'rgba(245, 158, 11, 0.35)',
      '--text-primary': '#fffbeb',
      '--text-secondary': '#fef3c7',
      '--text-muted': '#fde68a',
      '--border': '#573a1a'
    }
  },
  midnight: {
    id: 'midnight',
    name: 'Midnight Ocean',
    vars: {
      '--bg-base': '#050c1e',
      '--bg-primary': '#050c1e',
      '--bg-surface': '#0b1633',
      '--bg-card': '#12224d',
      '--accent': '#06b6d4',
      '--accent-glow': 'rgba(6, 182, 212, 0.35)',
      '--text-primary': '#ecfeff',
      '--text-secondary': '#cffafe',
      '--text-muted': '#a5f3fc',
      '--border': '#1e3a75'
    }
  },
  cosmic: {
    id: 'cosmic',
    name: 'Cosmic Purple',
    vars: {
      '--bg-base': '#13091e',
      '--bg-primary': '#13091e',
      '--bg-surface': '#1f1030',
      '--bg-card': '#2e1847',
      '--accent': '#8b5cf6',
      '--accent-glow': 'rgba(139, 92, 246, 0.35)',
      '--text-primary': '#faf5ff',
      '--text-secondary': '#f3e8ff',
      '--text-muted': '#e9d5ff',
      '--border': '#4c2875'
    }
  },
  sunshine: {
    id: 'sunshine',
    name: 'Rural Sunshine (High Contrast Light)',
    vars: {
      '--bg-base': '#f1f5f9',
      '--bg-primary': '#f8fafc',
      '--bg-surface': '#ffffff',
      '--bg-card': '#ffffff',
      '--accent': '#1d4ed8',
      '--accent-glow': 'rgba(29, 78, 216, 0.18)',
      '--text-primary': '#0f172a',
      '--text-secondary': '#1e293b',
      '--text-muted': '#475569',
      '--border': '#cbd5e1'
    }
  }
};

export const applyTheme = (themeId) => {
  const theme = THEMES[themeId] || THEMES.default;
  const root = document.documentElement;
  Object.entries(theme.vars).forEach(([key, val]) => {
    root.style.setProperty(key, val);
  });
  root.setAttribute('data-theme', theme.id);
  localStorage.setItem('eduquest_theme', theme.id);
  window.dispatchEvent(new Event('themechanged'));
};

export const initTheme = () => {
  const saved = localStorage.getItem('eduquest_theme') || 'default';
  applyTheme(saved);
};
