# Brand mark

One mark, one file, every surface.

![Magneetar mark](../branding/icon-128.png)

## The mark

An **M** drawn as a single monoline glyph — three strokes, round caps and joins —
or "a signal that stays where you left it". It reads as a letter at 1024 px and
still reads as a letter at 16 px, which is why it is the only mark we use.

| Property | Value |
|---|---|
| Master artwork | `branding/magneetar-mark.svg` (512 × 512) |
| Monochrome variant | `branding/magneetar-mark-mono.svg` (tile removed, `currentColor`) |
| Glyph | `M148 360 V152 L256 295 L364 152 V360`, stroke 60 (21.9% of glyph width) |
| Tile | squircle, corner radius 116/512 (22.7%) |
| Tile gradient | `#D470B4` → `#C0549C` (55%) → `#8E2A6E`, 135° |
| Glyph colour | `#FFFFFF` |

Colours come from the dashboard accent tokens (`--mag-accent-bright`,
`--mag-accent`, plus a lighter tint), so the icon and the UI never disagree.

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
