# Visual design: white, black, wine

This page records the palette, the rules we follow, and why the product moved
from a dark wine field to a white one on 2026-12-27.

## Why the palette changed again

The first pass put wine everywhere: page field, cards, panels, borders and
gradients. On screen it read as one flat purple mass. Nothing stood out, so the
product graphics looked muddy next to the clean black-and-white launcher mark.
The audit found the same causes the first pass tried to fix:

1. **Wine was doing three jobs at once** — field, surface and accent. One colour
   cannot be read as "background" and "action" on the same screen.
2. **Text had no black end.** Body text was tinted pink-white, so headings lost
   their weight and small labels looked disabled.
3. **The dashboard was the worst case.** A wine page, wine cards and wine
   borders made the map and the panels fight. Nothing framed the content.
4. **Status colours leaked into decoration.** Emerald marked active tabs and
   map toggles, so "selected" looked like "healthy".

## The palette

| Role | Token | Value | Share | Use |
|---|---|---|---|---|
| Page field | `mag.bg` | `#FAF7F5` | ~70% | Every page background |
| Card | `mag.surface` | `#FFFFFF` | — | Panels, cards, forms |
| Inset | `mag.surface-raised` | `#F3EDEA` | — | Quiet bands, hover rows |
| Border | `mag.border` | `#E7DCD7` | — | Default border |
| Border lift | `mag.border-light` | `#D6C4BE` | — | Hover border |
| Text | `mag.text` | `#161013` | ~25% | Headlines, numbers, body |
| Text 2 | `mag.text-dim` | `#3B2C33` | — | Strong body |
| Text 3 | `mag.text-muted` | `#524049` | — | Body, labels |
| Text 4 | `mag.text-4` | `#6A5560` | — | Small labels only |
| Black field | `mag.ink` | `#0D0710` | — | Footer, dark bands, map chrome |
| Black raised | `mag.ink-raised` | `#191020` | — | Chrome on black |
| Black card | `mag.ink-surface` | `#221726` | — | Cards on black |
| Black border | `mag.ink-border` | `#3A2B3A` | — | Border on black |
| Black text | `mag.ink-text` | `#FBF7FA` | — | Headlines on black |
| Black text 2 | `mag.ink-text-dim` | `#E3D2DD` | — | Body on black |
| Black text 3 | `mag.ink-text-muted` | `#B9A2B0` | — | Labels on black |
| Accent | `mag.primary` | `#A8327F` | ~3% | Buttons, links, active states |
| Accent bright | `mag.primary-bright` | `#E47CC0` | — | Accent on black only |
| Accent dim | `mag.primary-dim` | `#8A2868` | — | Pressed states, deep links |
| Status ok | `STATUS.ok` | `#10B981` | <1% | Online, protected, success |
| Status warn | `STATUS.warn` | `#F59E0B` | <1% | Attention |
| Status danger | `STATUS.danger` | `#FF6B6B` | <1% | Threat, destructive |

Measured contrast (2026-12-27, against `#FAF7F5` / `#FFFFFF` / `#F3EDEA`):

- `#161013` 17.6 / 18.8 / 16.2
- `#3B2C33` 12.4 / 13.2 / 11.4
- `#524049` 8.6 / 9.2 / 8.3
- `#6A5560` 6.4 / 6.8 / 5.9
- `#A8327F` 5.7 / 6.1 / 5.3 — safe for links and small accents on light
- `#8A2868` 7.6 / 8.1 / 7.0
- White on `#A8327F` 6.1
- `#E47CC0` 2.5 on white — **black surfaces only**

Status text on light surfaces uses the dark tones: `emerald-700`,
`amber-700`, `red-600`. The 400 tones are for black surfaces only.

## Rules

1. **White is the page, black is the text, wine is the accent.** Wine is never
   a page or panel background. The only wine field allowed is the brand mark.
2. **Black is a band, not the page.** The footer, one CTA band and the map
   chrome use `mag.ink`. The dashboard sidebar and right panel are white, so
   the two side panels read as one surface. Text inside black areas uses the
   `mag-ink-text*` family.
3. **One accent.** Wine owns primary buttons, links, focused fields and active
   states. Nothing else is wine, and bright wine is only used on black.
4. **Status colours report status.** Emerald, amber and red may label a real
   state (online, attention, danger) but never a selected tab, a toggle or a
   decorative icon tile.
5. **Depth comes from a border and a small shadow**, not from another
   background. Cards are white on paper with `mag.border` and `elevation-*`.
6. **Hairlines are warm grey.** `mag.border` on light, `mag.ink-border` on
   black. No white 1px lines on light surfaces.
7. **Body text never uses alpha.** The hierarchy is the four solid text tokens.
8. **Section rhythm:** paper → warm band (`section-darker`) → paper → black
   band (`section-ink`) → paper → black CTA and footer.

## Graphics inventory

| Graphic | Source | Rule |
|---|---|---|
| Brand mark | `branding/magneetar-mark.svg` | Wine tile, white M, never recoloured |
| Command Center screenshots | `dashboard/public/screenshots/` | Real captures from the demo account; copied from `docs/screenshots/` |
| Map | `map/MapView.tsx` | Dark basemap as its own canvas, light glass controls, wine trail |
| Heatmap | `map/LocationHeatmap.tsx` | Wine ramp `#D6C4BE → #A8327F → #8A2868` |
| Auth background | `.landing-vignette` | Two very quiet wine radials |

## Removed as stale

- The wine page field, wine cards, wine borders and wine gradients.
- The hand-drawn product preview and every `<img>` that pointed at it. The
  landing now shows one real capture at a time, chosen by a tab.
- Unused effect components: `BlurText`, `CursorGlow`, `PremiumReveal`,
  `TextReveal`, `MobileBottomNav`.
- Unused hooks and data modules: `useParallax`, `useWaari`, `abTest`, `i18n`,
  `productStats`, `sentry`, `useDeviceStore`.
- Emerald decoration: active tabs, map toggles, install-prompt tiles, command
  group borders and category icons.

## Research basis

- **Material dark theme:** elevation is a lighter surface, colour is limited to
  accents, body text needs 4.5:1. The same layering rule drives the white shell:
  white cards on paper, black bands only for rhythm.
  <https://material.io/design/color/dark-theme.html>
- **Apple HIG (Color):** aim for 7:1 on small text and test every colour against
  its real background. <https://developer.apple.com/design/human-interface-guidelines/color>
- **WCAG 2.2:** 4.5:1 for normal text, 3:1 for large text and controls.
  <https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html>
- **Luxury palette practice:** restraint is the signal. One deep anchor, one
  bright accent, quiet neutrals; spend the brightest colour on small moments.
  <https://baseline.is/guides/brand-color-palette>
