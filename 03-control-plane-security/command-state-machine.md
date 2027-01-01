# Control Plane & Security State Machine

Pin: `badb11b9` · Code: `server/routes/dashboard_commands.py`, `server/routes/devices.py`, `server/models.py`, `android-app/.../TrackingService.kt`, `RecentCommandTracker.kt`, `SmsCommandReceiver.kt`, `MagneetarMessagingService.kt` · Model: `scripts/command_replay_model.py` · Paper: `05-outputs/papers/paper3-control-plane.tex`.

## Server states

`pending` → `executed` → (`failed`) or `expired`. The device ack validator
(`CommandAck`, `models.py`) accepts only `executed` or `failed`; a
`failure_reason` is stored only on `failed` and cleared on `executed`. An ack
updates `WHERE id=? AND device_id=?`, so a device cannot ack another device's
command.

## TTLs (`dashboard_commands.py:86-89`)

| Command class | Poll TTL | Note |
| :--- | :--- | :--- |
| wipe, lock, alarm | 5 min | priority forced to 1; wipe also needs `CONFIRMED_WIPE` + step-up password |
| capture_photo(_front), capture_audio, location_burst, ping | 30 min | priority as requested |
| lost_mode | 24 h (1440 min) | persists across an outage |
| any command via SMS relay | 24 h | used when device offline > 300 s, SMS enabled, device key set |

Rate limits: 20 commands/min per actor; 5 SMS commands/min per device.
Identical pending automatic commands are de-duplicated at issue.

## Device poll and at-most-once tracker

- Poll every 30 s: `WAIT_BETWEEN_COMMANDS_MS = 30_000L` (`TrackingService.kt:227`). Comments that say "every 10s" are stale; stale locations at pin `badb11b9`: `RecentCommandTracker.kt:11,16-17` and `TrackingService.kt:2071,2103,2111,2307,2332`.
- `RecentCommandTracker` retention = 60 min (`RecentCommandTracker.kt:108`); entries older than 2× retention are pruned on write (`:97`); `statusOf` returns null when the stored time is older than retention (`:68-76`).
- `remember(id, status)` overwrites the entry with a fresh timestamp (`:58-61`); pinned by `RecentCommandTrackerTest` test `re-remembering refreshes the window` (test 4/8).
- `ackCommand` calls `recentCommands.remember(id, status)` BEFORE the network POST (`TrackingService.kt:2371`), so the record is written before any ack attempt and is **re-dated on each re-ack** (R1 Anara MAJOR 1 resolved: the refresh policy is the actual code).
- Poll loop consults `statusOf(id)`; a known status re-acks instead of re-executing.
- Ack network error (-1) or 401 goes to `OfflineOutbox`, flushed before the next poll; 403/429/500 do not.

## Measured replay model `[MEASURED]` in the model

20,000 Monte Carlo trials per cell, seed 20261231; raw output archived in `raw_command_replay.jsonl` (36 cells with execution histograms). Analytic matches MC within 0.01 per cell.

| Command class (TTL) | p | No tracker | No-refresh bound (hypothetical) | Actual refresh, 30 s poll | Refresh, 61 min poll gap |
| :--- | :---: | :---: | :---: | :---: | :---: |
| wipe/lock/alarm (5 min) | 1.0 | 10.00 | 1.00 | 1.00 | 1.00 |
| capture/location/burst (30 min) | 1.0 | 60.00 | 1.00 | 1.00 | 1.00 |
| lost_mode (24 h) | 0.5 | 2.00 | 1.00 | 1.00 | 2.00 |
| lost_mode (24 h) | 1.0 | 2880.00 | 24.00 | 1.00 | 24.00 |

Invariant (revised): under the actual refresh policy, poll-path at-most-once
holds iff consecutive poll gaps ≤ retention. With a continuous 30 s poll the
record never lapses and E[N] = 1 for every class. TTL ≤ retention still
matters for outages: if retention ≥ max TTL, any outage short enough for the
command to survive (gap < TTL) is also shorter than retention, so the record
cannot lapse. `lost_mode` violates TTL ≤ retention (1440 min > 60 min): at
p = 1 with a 61 min poll gap the model gives 24 executions. At p ≤ 0.5,
`0.5^120 ≈ 7.5e-37`, so the practical risk is a poll outage longer than an
hour, not ack loss.

## Coverage gaps `[MEASURED]` (code inspection)

1. **Retention < longest TTL.** `lost_mode` TTL 24 h > 60 min retention. Under
   the refresh policy a device that stops polling for > 60 min while a
   lost_mode command is pending re-executes it on its next poll (up to 24
   times in 24 h if it polls about once per retention window). A device that
   keeps polling is not affected. Fix: set retention ≥ max TTL, or cap
   lost_mode TTL. `[PENDING]` test.
2. **Non-poll paths skip the tracker.** Only the poll loop calls
   `recentCommands.statusOf`. The FCM path (`MagneetarMessagingService.executeCommand`)
   and SMS/P2P handoffs (`TrackingService.onStartCommand`, lines 480–496 call
   `handleCommand` directly) do not. A duplicate push, or SMS/P2P plus poll,
   can execute twice. Fix: move the `statusOf` check into `handleCommand`.
   `[PENDING]` replay test.

## SMS auth `[MEASURED]` (code)

Pairing code = first 8 hex of SHA-256(device key) = 32 bits. Sender allowlist
(relay number or Termii sender "Magneetar"); degrades to code-only if no relay
number is stored. 5 failures → 24 h cooldown. At max 5 guesses/day,
`5/2^32 = 1.16e-9` per day; single-attempt success `2.33e-10`. Expected
time to first success: without replacement `2^32/(2·5) ≈ 4.3e8` days
(≈ 1.18e6 years at 365 d/yr); independent guesses `2^32/5 ≈ 8.6e8` days
(≈ 2.35e6 years). Safety conclusion is the same under either model.

## Tests `[MEASURED]`

- `pytest tests/test_api.py -q -k "command or ack or sms_relay or priority or expire"` → 49 passed, 83 deselected.
- `RecentCommandTrackerTest` 8/8, `SmsCommandTest` 13/13 (JVM).
- Selected tests include idempotent re-ack, stale auto-expire, pending-within-window, failed-ack not redelivered, SMS relay and fallback, urgent priority.
