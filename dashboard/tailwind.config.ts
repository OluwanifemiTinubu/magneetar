import type { Config } from 'tailwindcss';

const config: Config = {
  // The theme switch puts `dark` on <html>, so `dark:` utilities must follow
  // the class, not the OS setting.
  darkMode: 'class',
  content: [
    './src/pages/**/*.{js,ts,jsx,tsx,mdx}',
    './src/components/**/*.{js,ts,jsx,tsx,mdx}',
    './src/app/**/*.{js,ts,jsx,tsx,mdx}',
    // src/lib holds class names too — e.g. DARK_TILE_CLASS in lib/mapTiles.ts.
    // Without this glob Tailwind cannot see them and silently drops the rule.
    './src/lib/**/*.{js,ts,jsx,tsx,mdx}',
  ],
  theme: {
    extend: {
      colors: {
        mag: {
          // Light-first palette — white, black, wine. White is the page and
          // the cards, black is the text and the sidebar, wine is the one
          // accent. The ratio is roughly 70 / 25 / 3.
          bg: 'rgb(var(--mag-bg) / <alpha-value>)',
          surface: 'rgb(var(--mag-surface) / <alpha-value>)',
          'surface-raised': 'rgb(var(--mag-surface-raised) / <alpha-value>)',
          border: 'rgb(var(--mag-border) / <alpha-value>)',
          'border-light': 'rgb(var(--mag-border-light) / <alpha-value>)',

          // Landing page — one white page, one quiet warm band.
          landing: 'rgb(var(--mag-landing) / <alpha-value>)',
          'landing-chrome': 'rgb(var(--mag-landing-chrome) / <alpha-value>)',
          'landing-side': 'rgb(var(--mag-landing-side) / <alpha-value>)',
          'landing-border': 'rgb(var(--mag-landing-border) / <alpha-value>)',

          // Ink — black surfaces: sidebar, footer, the dark CTA band and the
          // product preview. Text on these uses the ink-text family.
          ink: 'rgb(var(--mag-ink) / <alpha-value>)',
          'ink-raised': 'rgb(var(--mag-ink-raised) / <alpha-value>)',
          'ink-surface': 'rgb(var(--mag-ink-surface) / <alpha-value>)',
          'ink-border': 'rgb(var(--mag-ink-border) / <alpha-value>)',
          'ink-border-bright': 'rgb(var(--mag-ink-border-bright) / <alpha-value>)',
          'ink-text': 'rgb(var(--mag-ink-text) / <alpha-value>)',
          'ink-text-dim': 'rgb(var(--mag-ink-text-dim) / <alpha-value>)',
          'ink-text-muted': 'rgb(var(--mag-ink-text-muted) / <alpha-value>)',

          // Primary — wine accent (the ONE brand color). Used ONLY for primary
          // actions, links, active states and focus rings. Status colors
          // (emerald/amber/red) are reserved for real status. Bright wine is
          // for black surfaces only; on white use mag.primary or primary-dim.
          primary: 'rgb(var(--mag-primary) / <alpha-value>)',
          'primary-bright': 'rgb(var(--mag-primary-bright) / <alpha-value>)',
          'primary-dim': 'rgb(var(--mag-primary-dim) / <alpha-value>)',
          'primary-glow': 'var(--mag-primary-glow)',

          // Danger
          danger: 'rgb(var(--mag-danger) / <alpha-value>)',
          'danger-glow': 'var(--mag-danger-glow)',

          // Warning
          warning: 'rgb(var(--mag-warning) / <alpha-value>)',
          'warning-glow': 'var(--mag-warning-glow)',

          // Text on light surfaces — every tier clears WCAG AA on mag.bg,
          // mag.surface and mag.surface-raised. Measured 2026-12-27:
          //   dim    #3B2C33 → 12.7 / 13.7 / 12.4
          //   muted  #524049 →  8.6 /  9.2 /  8.3
          //   text-4 #6A5560 →  7.1 /  7.6 /  6.9
          text: 'rgb(var(--mag-text) / <alpha-value>)',
          'text-dim': 'rgb(var(--mag-text-dim) / <alpha-value>)',
          'text-muted': 'rgb(var(--mag-text-muted) / <alpha-value>)',
          // Text hierarchy levels (for panel/stat typography)
          'text-1': 'rgb(var(--mag-text-1) / <alpha-value>)',
          'text-2': 'rgb(var(--mag-text-2) / <alpha-value>)',
          'text-3': 'rgb(var(--mag-text-3) / <alpha-value>)',
          'text-4': 'rgb(var(--mag-text-4) / <alpha-value>)',
        },
      },
      fontFamily: {
        mono: ['var(--font-jetbrains)', '"SF Mono"', '"Share Tech Mono"', 'monospace'],
        sans: ['var(--font-inter)', '"SF Pro"', 'system-ui', 'sans-serif'],
        // FIX: font-display was undefined — now maps to Inter with display swap
        display: ['var(--font-inter)', '"SF Pro"', 'system-ui', 'sans-serif'],
      },
      boxShadow: {
        'glow-sm': '0 0 12px rgba(168, 50, 127, 0.10)',
        'glow-md': '0 0 24px rgba(168, 50, 127, 0.14)',
        'glow-lg': '0 0 48px rgba(168, 50, 127, 0.18)',
        'glow-xl': '0 8px 64px rgba(168, 50, 127, 0.22)',
        'elevation-1': '0 1px 2px rgba(22, 16, 19, 0.06)',
        'elevation-2': '0 2px 8px rgba(22, 16, 19, 0.07)',
        'elevation-3': '0 12px 32px rgba(22, 16, 19, 0.09)',
        'elevation-4': '0 24px 64px rgba(22, 16, 19, 0.16)',
      },
      backgroundImage: {
        'gradient-radial': 'radial-gradient(var(--tw-gradient-stops))',
        'gradient-conic': 'conic-gradient(from 180deg at 50% 50%, var(--tw-gradient-stops))',
        'grid-dark': `linear-gradient(rgba(22, 16, 19, 0.045) 1px, transparent 1px),
                      linear-gradient(90deg, rgba(22, 16, 19, 0.045) 1px, transparent 1px)`,
      },
      animation: {
        'pulse-slow': 'pulse 3s cubic-bezier(0.4, 0, 0.6, 1) infinite',
        float: 'float 6s ease-in-out infinite',
        'float-slow': 'float 8s ease-in-out infinite',
        'glow-pulse': 'glowPulse 3s ease-in-out infinite',
        'slide-up': 'slideUp 0.5s cubic-bezier(0.16, 1, 0.3, 1)',
        'fade-in': 'fadeIn 0.6s ease-out',
        'scale-in': 'scaleIn 0.4s cubic-bezier(0.16, 1, 0.3, 1)',
      },
      keyframes: {
        float: {
          '0%, 100%': { transform: 'translateY(0px)' },
          '50%': { transform: 'translateY(-12px)' },
        },
        glowPulse: {
          '0%, 100%': { opacity: '0.5' },
          '50%': { opacity: '1' },
        },
        slideUp: {
          '0%': { opacity: '0', transform: 'translateY(20px)' },
          '100%': { opacity: '1', transform: 'translateY(0)' },
        },
        fadeIn: {
          '0%': { opacity: '0' },
          '100%': { opacity: '1' },
        },
        scaleIn: {
          '0%': { opacity: '0', transform: 'scale(0.95)' },
          '100%': { opacity: '1', transform: 'scale(1)' },
        },
      },
    },
  },
  plugins: [],
};

export default config;
