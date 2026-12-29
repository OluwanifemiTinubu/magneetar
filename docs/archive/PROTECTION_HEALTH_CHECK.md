# Protection Health Check

## Rule
Never show "protected" if a required check fails or is unknown. Show "CHECKING" until real state arrives.

## Checks (Android Home)
- Tracking (device online within 5 min)
- Device Admin active
- Location fix present
- Battery above 20%

## Scoring
Shared scorer `SecurityScore.of()` used by both Home and Security screens, so they cannot disagree.

## States
- Loading: show "CHECKING", no score.
- Offline: show "OFFLINE" with last-seen time.
- Not signed in: show "NOT SIGNED IN", no score.
- No device: show "NO DEVICE".
- All checks pass: score >= 80, "All four checks pass".
- Any check fails: list failing checks, score lower.

## Health endpoint (server)
`GET /api/dashboard/devices` returns `is_online`, `battery_percent`, `lat`, `lng` used by the checks above. No synthetic "protected" flag is sent.
