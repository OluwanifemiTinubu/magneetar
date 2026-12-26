# Android Design System

## Tokens
- Background #300A24, surface #431334, divider #6A3A5B.
- Text #FFFFFF, secondary #D9C7D3.
- Button #A8327F, link/icon #E47CC0.
- Status: ok #10B981, warn #F59E0B, error #FF6B6B.
- Corners 6-8dp. Padding 24dp. Primary button 56dp. Touch target 48dp+.

## Typography
- Inter (sans-serif). Headline 28sp bold (welcome 32). Body 16sp. Secondary 14sp. Nav 13sp. Sentence case.

## Components
- Primary button: filled #A8327F, 56dp, 6dp corners.
- Outlined secondary: 52dp, border #9A6B8C.
- Text link: #E47CC0, quiet.
- Info row: icon, title, detail.
- Status card: shield icon, centred title and line.
- Checks panel: bordered, 60dp rows, dividers, value right (amber when failing).
- Bottom nav: 72dp, #24071B, icons over labels, active #E47CC0.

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
