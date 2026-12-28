# Android Design System

## Tokens
- Background #FAF7F5 (paper), surface #FFFFFF, divider #E7DCD7.
- Text #161013, secondary #524049.
- Button #A8327F with white text, link/icon #8A2868.
- Status text: ok #047857, warn #B45309, error #B91C1C.
- Corners 6-8dp. Padding 24dp. Primary button 56dp. Touch target 48dp+.
- The app is light-only (`forceDarkAllowed=false`); the old dark wine theme
  is gone. Values mirror `dashboard/src/lib/tokens.ts`.

## Typography
- Inter (sans-serif). Headline 28sp bold (welcome 32). Body 16sp. Secondary 14sp. Nav 13sp. Sentence case.

## Components
- Primary button: filled #A8327F, 56dp, 6dp corners, white label.
- Outlined secondary: 52dp, border #D6C4BE.
- Text link: #8A2868, quiet.
- Info row: icon, title, detail.
- Status card: shield icon, centred title and line.
- Checks panel: bordered, 60dp rows, dividers, value right (amber when failing).
- Bottom nav: 72dp, #FFFFFF, icons over labels, active #A8327F.

## Rules
- Deep wine, flat surfaces. No gradients or decorative glows.
- One line-icon set. No `android.R.drawable` system icons.
- Status colours only for status.
- Respect system font size: test at 1.3x and 2x. Content scrolls; buttons never clip.
- Logo centred everywhere (splash, headers, auth, web).

## Screens (approved order)
1. Tokens, components, logo centred — done.
2. Permission counter/index fix + tests — done.
3. Permission + welcome — done.
4. Home states from real checks — done (actions); full shield card pending.
