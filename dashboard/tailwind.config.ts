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
          // Light-first palette — white, black, wine. White is the page and
          // the cards, black is the text and the sidebar, wine is the one
          // accent. The ratio is roughly 70 / 25 / 3.
          bg: '#FAF7F5',
          surface: '#FFFFFF',
          'surface-raised': '#F3EDEA',
          border: '#E7DCD7',
          'border-light': '#D6C4BE',

          // Landing page — one white page, one quiet warm band.
          landing: '#FFFFFF',
          'landing-chrome': '#F3EDEA',
          'landing-side': '#FAF7F5',
          'landing-border': '#E7DCD7',

          // Ink — black surfaces: sidebar, footer, the dark CTA band and the
          // product preview. Text on these uses the ink-text family.
          ink: '#0D0710',
          'ink-raised': '#191020',
          'ink-surface': '#221726',
          'ink-border': '#3A2B3A',
          'ink-border-bright': '#553D53',
          'ink-text': '#FBF7FA',
          'ink-text-dim': '#E3D2DD',
          'ink-text-muted': '#B9A2B0',

          // Primary — wine accent (the ONE brand color). Used ONLY for primary
          // actions, links, active states and focus rings. Status colors
          // (emerald/amber/red) are reserved for real status. Bright wine is
          // for black surfaces only; on white use mag.primary or primary-dim.
          primary: '#A8327F',
          'primary-bright': '#E47CC0',
          'primary-dim': '#8A2868',
          'primary-glow': 'rgba(168, 50, 127, 0.10)',

          // Danger
          danger: '#FF6B6B',
          'danger-glow': 'rgba(255, 107, 107, 0.15)',

          // Warning
          warning: '#f59e0b',
          'warning-glow': 'rgba(245, 158, 11, 0.15)',

          // Text on light surfaces — every tier clears WCAG AA on mag.bg,
          // mag.surface and mag.surface-raised. Measured 2026-12-27:
          //   dim    #3B2C33 → 12.7 / 13.7 / 12.4
          //   muted  #6A5560 →  7.1 /  7.6 /  6.9
          //   text-4 #7D6772 →  4.9 /  5.3 /  4.8
          text: '#161013',
          'text-dim': '#3B2C33',
          'text-muted': '#6A5560',
          // Text hierarchy levels (for panel/stat typography)
          'text-1': '#161013',
          'text-2': '#3B2C33',
          'text-3': '#6A5560',
          'text-4': '#7D6772',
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
