/**
 * Magneetar Brand Tokens — single source of truth (2026-09-09)
 *
 * ONE brand accent across web + Android: aubergine magenta. Chosen to
 * complement the black/white launcher icon and read "serious security
 * tool" on pure black surfaces.
 *
 * COLOR CONTRACT (2026-12-27):
 *  - White  = headline text, key numbers, primary text. About 7% of pixels.
 *  - Wine   = surfaces and brand weight. About 30% of pixels.
 *  - Black  = page field, footer, inset wells, map. About 60% of pixels.
 *  - Accent = aubergine magenta. About 3% of pixels: primary buttons,
 *    active nav/states, focus rings, links, armed states. The ONE brand
 *    color; never use it for body text (2.87:1 on the page background).
 *  - Status colors are STATUS ONLY and must never be repurposed as
 *    decoration: emerald = online/protected/success, amber = attention,
 *    red = threat/destructive. They are the only other hues on screen.
 *  - Consumers:
 *      web    → tailwind.config.ts `mag.primary` family (keep in sync)
 *               globals.css `:root { --mag-accent* }` (keep in sync)
 *      android→ res/values/colors.xml `md_theme_primary` family (keep in sync)
 *      stitch → the seed prompts reference these exact hex values
 *
 * If you change a value here, change it in all four places or the
 * platforms drift (which is exactly what this file exists to prevent).
 */

export const ACCENT = {
  /** Deep wine — the brand accent (primary button). */
  base: '#A8327F',
  /** Brighter wine — links, pressed states, on-dark small accents / focus. */
  bright: '#E47CC0',
  /** Dimmed wine — hover/active fills on primary buttons. */
  dim: '#8A2868',
  /** RGB triplet of base, for rgba() composition. */
  rgb: '168, 50, 127',
} as const;

export const STATUS = {
  /** Online / protected / success. */
  ok: '#10B981',
  /** Attention needed. */
  warn: '#F59E0B',
  /** Threat / destructive. */
  danger: '#FF6B6B',
} as const;

/**
 * Ink — the black end of the palette. Reserve it for the page field and
 * inset wells; cards sit above it in wine. Never put ink and wine on the
 * same layer without a border or a shadow between them.
 */
export const INK = {
  /** Deepest field — hero base, footer, CTA band, map canvas. */
  base: '#0B0409',
  /** Raised black — window chrome, code blocks, inset wells. */
  raised: '#140711',
} as const;

/** Surfaces — the wine scale shared by the web dashboard and the app. */
export const SURFACE = {
  /** Page background (deep wine). */
  webBg: '#300A24',
  /** Android background. */
  androidBg: '#300A24',
  /** Secondary surface, one step above the page. */
  base: '#3A0E2C',
  /** Elevated card (wine). */
  raised: '#431334',
  /** Border between surfaces. */
  line: '#5A1C46',
  /** Border on hover / focus. */
  lineBright: '#7A2A60',
} as const;

/** Radii + spacing rhythm shared across platforms (dp == px at 1x). */
export const RHYTHM = {
  radiusCard: 16,
  radiusPill: 999,
  spaceUnit: 4,
} as const;

/**
 * Icon size scale — the only values an icon may be rendered at.
 *
 * Icons previously shipped at seventeen distinct sizes, including the
 * near-duplicates 13/14, 15/16, 17/18 and 8/9/10/11/12. With no scale, two icons
 * of the same kind rendered at different weights on the same screen, which is
 * what made the iconography read as unfinished. Guarded by legibility.test.ts.
 *
 *  12 → inline glyph beside 11px text    |  20 → prominent control
 *  14 → compact control                   |  24 → feature / modal mark
 *  16 → default (buttons, list rows)      |  32, 40 → hero and empty states
 *  64 → hero illustration (not a UI icon)
 */
export const ICON_SIZES = [12, 14, 16, 18, 20, 24, 32, 40, 64] as const;

/** Lucide's own default. Any override is a drift signal — do not add one. */
export const ICON_STROKE_WIDTH = 2;

/** CSS custom properties mirroring this module (see globals.css :root). */
export const ACCENT_CSS_VARS = {
  accent: 'var(--mag-accent)',
  accentBright: 'var(--mag-accent-bright)',
  accentDim: 'var(--mag-accent-dim)',
} as const;
