export default {
  content: {
    relative: true,
    files: ['./**/*.{js,jsx}'],
  },
  important: '.patient-registry',
  corePlugins: { preflight: false },
  theme: {
    extend: {
      colors: {
        paper: 'var(--paper)',
        surface: 'var(--surface)',
        mist: 'var(--mist)',
        'mist-strong': 'var(--mist-strong)',
        ink: 'var(--ink)',
        'ink-soft': 'var(--ink-soft)',
        'ink-faint': 'var(--ink-faint)',
        line: 'var(--line)',
        'line-soft': 'var(--line-soft)',
        brand: 'var(--brand)',
        'brand-strong': 'var(--brand-strong)',
        'brand-tint': 'var(--brand-tint)',
        'brand-wash': 'var(--brand-wash)',
        'brand-line': 'var(--brand-line)',
        signal: 'var(--signal)',
        'signal-strong': 'var(--signal-strong)',
        'signal-tint': 'var(--signal-tint)',
        'signal-line': 'var(--signal-line)',
      },
      fontFamily: {
        sans: ['var(--font-instrument)', 'ui-sans-serif', 'system-ui', 'sans-serif'],
        mono: ['var(--font-plex-mono)', 'ui-monospace', 'monospace'],
      },
    },
  },
};
