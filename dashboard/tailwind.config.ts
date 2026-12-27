import type { Config } from 'tailwindcss';

const config: Config = {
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
          // Dark-first palette — white, wine, black. Black is the field,
          // wine is the surface, white is the text. The ratio is roughly
          // 60 / 30 / 7, with the accent at 3% or less.
          ink: '#0B0409',
          'ink-raised': '#140711',
          bg: '#300A24',
          surface: '#3A0E2C',
          'surface-raised': '#431334',
          border: '#5A1C46',
          'border-light': '#7A2A60',

          // Landing page — the same wine scale as the dashboard. One page
          // background (mag.bg), one card surface (mag.landing), and one
          // darker chrome (mag.landing-side). Black bands use mag.ink.
          landing: '#3A0E2C',
          'landing-chrome': '#2A0820',
          'landing-side': '#26071C',
          'landing-border': '#5A1C46',

          // Primary — Aubergine magenta accent (the ONE brand color).
          // Used ONLY for primary actions, active states, focus rings, and
          // armed states. Status colors (emerald/amber/red) are reserved for
          // real status and must never be repurposed as decoration.
          // Chosen 2026-09-09 to match the black/white launcher icon and the
          // Android app's aubergine accent — one brand color, all platforms.
          primary: '#A8327F',
          'primary-bright': '#E47CC0',
          'primary-dim': '#8A2868',
          'primary-glow': 'rgba(168, 50, 127, 0.15)',

          // Danger
          danger: '#FF6B6B',
          'danger-glow': 'rgba(255, 107, 107, 0.15)',

          // Warning
          warning: '#f59e0b',
          'warning-glow': 'rgba(245, 158, 11, 0.15)',

          // Text hierarchy — every tier clears WCAG AA (4.5:1) against mag.bg,
          // mag.surface AND mag.surface-raised. Measured 2026-12-27:
          //   dim    #e6cfe0 → 12.03 / 11.23 / 10.40
          //   muted  #c4a3b8 →  7.77 /  7.25 /  6.72
          //   text-4 #b08fa5 →  6.13 /  5.72 /  5.30
          text: '#f9fafb',
          'text-dim': '#e6cfe0',
          'text-muted': '#c4a3b8',
          // Text hierarchy levels (for panel/stat typography)
          'text-1': '#f9fafb',
          'text-2': '#e6cfe0',
          'text-3': '#c4a3b8',
          'text-4': '#b08fa5',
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
        'elevation-1': '0 1px 2px rgba(0, 0, 0, 0.35)',
        'elevation-2': '0 2px 8px rgba(0, 0, 0, 0.35)',
        'elevation-3': '0 12px 32px rgba(0, 0, 0, 0.45)',
        'elevation-4': '0 24px 64px rgba(0, 0, 0, 0.55)',
      },
      backgroundImage: {
        'gradient-radial': 'radial-gradient(var(--tw-gradient-stops))',
        'gradient-conic': 'conic-gradient(from 180deg at 50% 50%, var(--tw-gradient-stops))',
        'grid-dark': `linear-gradient(rgba(255, 255, 255, 0.03) 1px, transparent 1px),
                      linear-gradient(90deg, rgba(255, 255, 255, 0.03) 1px, transparent 1px)`,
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
