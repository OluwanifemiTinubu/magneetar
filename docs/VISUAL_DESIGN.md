# Visual design: white, wine, black

This page records the palette research, the rules we now follow, and the
stale graphics we removed on 2026-12-27.

## What the review found

1. **The landing page broke its own colour contract.** The token file says
   emerald is a status colour only. The landing page used emerald for badges,
   card borders, icons, hover states, glows, and headline gradients. That made
   "protected" and "decoration" look the same.
2. **The page had four unrelated dark backgrounds.** Deep wine `#300A24`,
   near-black `#020408`, blue-black `#060a10`, and `gray-950` sat next to each
   other. No layer relationship, so the page felt assembled, not designed.
3. **Grey gradients read as dull.** Headline words such as "Protected at every
   step" used `gray-400 → gray-500`. Grey text on a wine page looks disabled.
4. **The product pictures were stale.** Four screenshots showed the old blue
   dashboard. Their files were deleted, but the landing, login and signup still
   asked for them, so those images were broken.
5. **Some CSS was referenced but never defined.** `landing-vignette` and
   `animate-fade-slide` were used on every auth page and had no rule. Those
   pages rendered flat.
6. **Leftover colours from older palettes.** Sky blue activity bars, a cyan
   privacy glow, a blue map trail, a teal focus ring, and `#1a1a2e` map
   fallbacks all survived the earlier rebrand.

## Research basis

- **Material dark theme:** dark surfaces get lighter with elevation; large
  areas stay dark and colour is limited to accents; body text needs at least
  4.5:1 contrast, and 15.8:1 is the recommended white-on-surface level.
  <https://material.io/design/color/dark-theme.html>
- **Apple HIG (Dark Mode, Color):** aim for 7:1 on small text, never below
  4.5:1; test every colour against its real background.
  <https://developer.apple.com/design/human-interface-guidelines/dark-mode>
- **Toptal, dark UI principles:** do not use true black as the whole theme;
  place black in the field and use a smaller range of raised tones for depth;
  highly saturated colour vibrates on dark surfaces, so use it sparingly.
  <https://www.toptal.com/designers/ui/dark-ui-design>
- **Luxury palette practice:** restraint is the signal. One deep anchor, one
  metallic or bright accent, one or two quiet neutrals; brightest colour is
  spent on small moments only. Burgundy with black, white and a metal reads
  established rather than loud.
  <https://coloracci.ai/blog/luxury-brand-color-palettes-high-end-products>
  <https://baseline.is/guides/brand-color-palette>
- **WCAG 2.2:** 4.5:1 for normal text, 3:1 for large text and controls.
  <https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html>

## The palette

| Role | Token | Value | Share | Use |
|---|---|---|---|---|
| Black field | `mag.ink` | `#0B0409` | ~60% | Page field, hero, footer, map canvas, code wells |
| Black raised | `mag.ink-raised` | `#140711` | — | Window chrome, inset wells |
| Wine page | `mag.bg` | `#300A24` | ~30% | Main page background |
| Wine surface | `mag.surface` | `#3A0E2C` | — | Cards and panels |
| Wine raised | `mag.surface-raised` | `#431334` | — | Hover, active rows, popovers |
| Wine border | `mag.border` | `#5A1C46` | — | Default border |
| Wine border light | `mag.border-light` | `#7A2A60` | — | Hover border |
| White | `mag.text` | `#F9FAFB` | ~7% | Headlines, key numbers |
| White step 2 | `mag.text-dim` | `#E6CFE0` | — | Strong body text |
| White step 3 | `mag.text-muted` | `#C4A3B8` | — | Body text |
| White step 4 | `mag.text-4` | `#B08FA5` | — | Small labels |
| Accent | `mag.primary` | `#A8327F` | ~3% | Primary button, active state |
| Accent bright | `mag.primary-bright` | `#E47CC0` | — | Links, focus, small details |
| Accent dim | `mag.primary-dim` | `#8A2868` | — | Hover fill |
| Status ok | `STATUS.ok` | `#10B981` | <1% | Online, protected, success |
| Status warn | `STATUS.warn` | `#F59E0B` | <1% | Attention |
| Status danger | `STATUS.danger` | `#FF6B6B` | <1% | Threat, destructive |

Measured contrast (2026-12-27): `#E6CFE0` 12.03 / 11.23 / 10.40,
`#C4A3B8` 7.77 / 7.25 / 6.72, `#B08FA5` 6.13 / 5.72 / 5.30 against
`#300A24` / `#3A0E2C` / `#431334`. Accent `#A8327F` is 2.87:1 on the page
background, so it is never used for body text.

## Rules

1. **Black is the field, wine is the surface, white is the text.** Do not use
   wine as a page field and do not put white cards on black without a wine
   step between them.
2. **One accent.** `#A8327F` and its bright variant own primary actions,
   links, focus rings, active nav and brand details. Nothing else is magenta.
3. **Status colours report status.** Emerald, amber and red may label a real
   state. They may not colour a badge, card, icon tile, glow or heading.
4. **White carries the hierarchy.** Body text steps down through
   `text-dim → text-muted → text-4`. Never use grey gradients for headings and
   never use alpha on text.
5. **One background per page, with black bands for rhythm.** A black section
   (`section-ink`) alternates with wine. Do not invent a new near-black.
6. **Depth comes from a lighter surface, a border and a shadow.** Not from
   another background colour.
7. **Hairlines are wine, not white.** A white 1px line at low alpha is the
   only specular detail, used on the top edge of a panel.

## Graphics inventory

| Graphic | Source | Rule |
|---|---|---|
| Brand mark | `branding/magneetar-mark.svg` | Wine tile, white M, never recoloured |
| Product preview | `dashboard/src/components/landing/ProductPreview.tsx` | Redrawn from tokens; labelled "interface preview", never "real capture" |
| Map | `map/MapView.tsx` | Black canvas, wine roads, white pin, accent trail |
| Heatmap | `map/LocationHeatmap.tsx` | Wine ramp `#5A1C46 → #8A2868 → #A8327F → #E47CC0` |
| Auth background | `.landing-vignette` | One wine radial, defined once |
| Section glow | `AuroraBackground` | Wine only; emerald is not a decoration colour |

## Removed as stale

- Four pre-wine product screenshots and every `<img>` that pointed at them.
- The Figma token pipeline, Storybook Figma add-ons, and the generated token
  files (earlier cleanup).
- Unused effect components: `BlurText`, `CursorGlow`, `PremiumReveal`,
  `TextReveal`, `MobileBottomNav`.
- Unused hooks and data modules: `useParallax`, `useWaari`, `abTest`, `i18n`,
  `productStats`, `sentry`, `useDeviceStore`.
- Undefined CSS classes `landing-vignette` and `animate-fade-slide` were
  given real definitions instead of being deleted, because live pages use them.
