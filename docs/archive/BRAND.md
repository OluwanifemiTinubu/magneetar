# Brand mark

One mark, one file, every surface.

![Magneetar mark](../../branding/icon-128.png)

## The mark

A sharp, filled **M** cut as one solid glyph — or "a signal that stays where you
left it". It reads as a letter at 1024 px and still reads as a letter at 16 px,
which is why it is the only mark we use.

| Property | Value |
|---|---|
| Master artwork | `branding/magneetar-mark.svg` (512 × 512) |
| Monochrome variant | `branding/magneetar-mark-mono.svg` (tile removed, `currentColor`) |
| Glyph | `M118 132H178L256 235L334 132H394V380H334V231L256 334L178 231V380H118Z`, filled (sharp M) |
| Tile | deep wine `#300A24`, curved outer corners `rx="116"` |
| Glyph colour | `#FFFFFF` |

The tile is deep wine `#300A24` and the glyph is white, so the mark reads on any
background. The rest of the UI takes its colours from
`dashboard/src/lib/tokens.ts` — that file is the only source of truth for
colour. This page only defines the mark geometry.

The full palette and its rules live in [VISUAL_DESIGN.md](VISUAL_DESIGN.md):
black field, wine surface, white text, one accent, status colours for status
only.

### Grid rules

- The glyph occupies **54%** of the tile width and is optically centred.
- Nothing important goes closer than **12%** to the tile edge, so no mask
  (iOS squircle, Android circle/squircle/teardrop) can cut it.
- The mark is never re-traced, re-drawn by hand, or given a second colour.

## Regenerate every asset

```bash
NODE_PATH=dashboard/node_modules node scripts/render-brand-assets.js
```

That is the only supported way to produce an icon. It writes:

| Output | Purpose |
|---|---|
| `branding/icon-{16,32,48,64,96,128,256,512}.png` | docs, README, favicons, exports |
| `dashboard/public/favicon.svg`, `icon-192.png`, `icon-512.png` | browser tab, PWA manifest |
| `dashboard/public/icon-maskable-512.png` | PWA maskable (full-bleed, opaque) |
| `dashboard/public/apple-icon.png` (180) | iOS home-screen bookmark |
| `dashboard/public/brand/mark.svg`, `mark-mono.svg` | in-app logo (nav, sidebar, auth, footer) |
| `android-app/.../mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher.png` | legacy launcher icons (API 24–25) |
| `android-app/.../drawable/magneetar_logo.png` (512) | splash + sign-in/sign-up/onboarding |
| `ios-app/.../AppIcon.appiconset/AppIcon.png` (1024) | iOS app icon |

Platform layers that cannot be a PNG — the Android adaptive icon — are hand
maintained but must keep the same geometry:

- `drawable/ic_launcher_background.xml` — the magenta gradient, full-bleed.
- `drawable/ic_launcher_foreground.xml` — the white glyph, scaled to 78% so it
  sits inside the 66 dp adaptive-icon safe circle.
- `drawable/ic_launcher_monochrome.xml` — the same glyph for Android 13+ themed
  icons (the system supplies the colour).

## Platform notes

- **iOS and maskable PWA icons are full-bleed squares.** The OS applies its own
  mask; transparent corners render as black. The render script does this for
  you (`fullBleed` variant).
- **Android adaptive foreground stays at 78% scale.** Larger looks right on a
  circle mask and gets clipped on a teardrop or squircle mask.
- **The monochrome layer is white.** It is an alpha mask; the system tints it.
- **Do not put the tile behind the wordmark** in copy — the mark stands alone,
  the name is set in type next to it at 25% letter-spacing (see `LandingNav`).
