# Magneetar Dashboard — UI Library

The dashboard UI for the Magneetar anti-theft product. Dark only, one brand
accent, and status colours used only for status.

## Source of truth

`src/lib/tokens.ts` holds the colour values. `tailwind.config.ts` mirrors them as
`mag.*`, and `src/app/globals.css` holds the `:root` variables and the panel
primitives. Change a colour in all three, or the platforms drift.

| Token | Value | Use |
|---|---|---|
| `mag.bg` | `#300A24` | Page background (deep wine) |
| `mag.surface` | `#3A0E2C` | Cards and panels |
| `mag.surface-raised` | `#431334` | Hover and selected surfaces |
| `mag.border` | `#5A1C46` | Hairlines and edges |
| `mag.primary` | `#A8327F` | Primary buttons, active states, focus |
| `mag.primary-bright` | `#E47CC0` | Links and small accents on dark |
| `mag.text` | `#f9fafb` | Body and headings |
| `mag.text-muted` | `#c4a3b8` | Secondary text (7.25:1 on surface) |
| emerald / amber / red | `#10B981` / `#F59E0B` / `#FF6B6B` | Status only |

Rules:

- Brand accent = primary actions, active navigation, focus rings, links.
- Status colours are for real status (online, attention, threat), never decoration.
- Every text tier clears WCAG AA on all three dark surfaces.

## Primitives (`src/app/globals.css`)

`mag-panel`, `mag-panel-elevated`, `mag-panel-header`, `mag-panel-label`,
`mag-badge` (+ `-secure`, `-elevated`, `-danger`, `-muted`), `mag-stat`,
`mag-stat-tile`, `mag-empty`, `mag-row`, `mag-field`, `mag-map-glass`,
`mag-danger-block`, `mag-warning-block`, `mag-hairline`, `mag-focus`,
`mag-eyebrow`, `btn-mag-primary`, `btn-mag-ghost`, `badge-dark`.

Use these before writing new surface, border or field classes.

## Components

### `ui/Button`

`variant`: `primary` | `secondary` | `danger` | `ghost` | `link`.
`size`: `sm` | `md` | `lg`. Also `loading`, `icon`, `iconPosition`, `fullWidth`.

### `ui/Card`

Compound card: `Card`, `Card.Header`, `Card.Body`, `Card.Footer`.
`variant`: `default` | `interactive` | `danger` | `success`.

### `ui/StatusIndicator`

`isOnline`, `signal` (`strong` | `medium` | `weak` | `none`), optional
`lastSeen`. Shows signal bars, a status dot and a label.

### `ui/CommandButton`

`command`, `label`, `icon`, `tone` (`primary` | `accent` | `warning` | `danger`),
`loading`, `disabled`, `onSend`. The caller owns confirmation.

### `map/MapView`

Reads its state from `useStore` and renders the Leaflet map, device marker,
trail, accuracy circle and map overlays. Load it with `ssr: false`.

### `panels/*`

`WaariPanel` (theft score), `EvidencePanel` (evidence locker),
`GeofencePanel` (safe zones), `ErrorPanel`. All use `mag-panel` chrome.

### Other UI

`Tabs`, `Skeleton`, `BottomSheet`, `Toast`, `CoordDisplay`,
`SkipNav`, `FocusIndicator`, `KeyboardShortcuts`, `MobileTabBar`,
`PwaInstallPrompt`, plus the landing-only `AuroraBackground`, `Spotlight`,
`MagneticButton`, `AnimatedCounter`.

## State

`src/store/useStore.ts` (Zustand) is the single store: devices, selected device,
locations, sidebar state and the active panel tab.

## Accessibility

- Keyboard: Tab moves, Enter/Space activates, Escape closes overlays.
- `mag-focus` gives every control a visible brand focus ring.
- Motion is decorative: `prefers-reduced-motion` stops all animation.
- Text contrast is tested in `src/__tests__/legibility.test.ts`.

## Tests and Storybook

```bash
npm test                 # unit tests (jest)
npm run test:e2e         # Playwright
npm run check:design-system
npm run storybook        # http://localhost:6006
npm run chromatic        # visual regression
```

`src/__tests__/mag-token-consistency.test.ts` fails the build when a component
uses a hard-coded surface, border or text colour instead of a token.

## Adding a component

1. Put it in `src/components/ui/` (or the closest folder).
2. Use `mag.*` tokens or the `mag-*` primitives. No raw hex in JSX.
3. Add a story and a unit test.
4. Run `npm test` and `npx tsc --noEmit`.
