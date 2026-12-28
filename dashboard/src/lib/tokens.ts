/**
 * Magneetar Brand Tokens — single source of truth (2026-12-27)
 *
 * ONE brand accent across web + Android: wine. Chosen to sit between a warm
 * white page and a deep black, and to read "serious security tool" without
 * the heavy, muddy wine field of the earlier dark theme.
 *
 * COLOR CONTRACT (2026-12-27):
 *  - White  = page field and card surfaces. About 70% of pixels.
 *  - Black  = text, the footer and one or two bands. About 25%.
 *  - Wine   = the brand accent and the one colour band. About 3% of pixels:
 *    primary buttons, links, active states, focus rings, small details.
 *    Wine is never a page background.
 *  - Status colors are STATUS ONLY and must never be repurposed as
 *    decoration: emerald = online/protected/success, amber = attention,
 *    red = threat/destructive.
 *  - On black surfaces (footer, CTA band, map chrome, product preview) use
 *    the ink* tokens below, never the light text tokens. The dashboard
 *    sidebar and right panel are white, not black.
 *  - Consumers:
 *      web    → tailwind.config.ts `mag.*` family (keep in sync)
 *               globals.css `:root { --mag-accent* }` (keep in sync)
 *      android→ res/values/colors.xml `md_theme_primary` family (keep in sync)
 *
 * If you change a value here, change it in all places or the platforms drift
 * (which is exactly what this file exists to prevent).
 */

export const ACCENT = {
  /** Deep wine — the brand accent (primary button). */
  base: '#A8327F',
  /** Bright wine — hover/link accent on BLACK surfaces only. */
  bright: '#E47CC0',
  /** Dimmed wine — pressed states, link text on light surfaces. */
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
  /** Status text on a light surface (4.5:1 or better on white). */
  okText: '#047857',
  warnText: '#B45309',
  dangerText: '#B91C1C',
} as const;

/** Light surfaces: the page is warm paper, cards are white. */
export const SURFACE = {
  /** Page field (warm paper). */
  webBg: '#FAF7F5',
  /** Android background follows the same paper field. */
  androidBg: '#FAF7F5',
  /** Cards, panels, the dashboard sidebar and right panel. */
  base: '#FFFFFF',
  /** Inset wells, hover rows, quiet sections. */
  raised: '#F3EDEA',
  /** Border between surfaces. */
  line: '#E7DCD7',
  /** Border on hover / focus. */
  lineBright: '#D6C4BE',
} as const;

/** Text on light surfaces — every tier clears WCAG AA on white. */
export const TEXT = {
  /** Headlines and key numbers. */
  base: '#161013',
  /** Strong body text. */
  dim: '#3B2C33',
  /** Body text. */
  muted: '#524049',
  /** Small labels only. */
  faint: '#6A5560',
} as const;

/**
 * Ink — the black end of the palette. Use it for the footer, the one dark CTA
 * band, the dark map canvas and the product preview. Text on ink uses the ink*
 * text tokens, not the light text tokens.
 */
export const INK = {
  /** Deepest field — footer, dark bands, map chrome. */
  base: '#0D0710',
  /** Raised black — window chrome, inset wells on black. */
  raised: '#191020',
  /** Card on black. */
  surface: '#221726',
  /** Border on black. */
  border: '#3A2B3A',
  /** Border on hover, on black. */
  borderBright: '#553D53',
  /** Headlines on black. */
  text: '#FBF7FA',
  /** Strong body text on black. */
  textDim: '#E3D2DD',
  /** Body text on black. */
  textMuted: '#B9A2B0',
} as const;

/** Radii + spacing rhythm shared across platforms (dp == px at 1x). */
export const RHYTHM = {
  radiusCard: 16,
  radiusPill: 999,
  spaceUnit: 4,
} as const;

/**
 * Icon size scale — the only values an icon may be rendered at.
 * Guarded by legibility.test.ts and e2e/design-system.spec.ts.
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
