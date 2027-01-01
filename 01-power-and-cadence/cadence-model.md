# Adaptive Cadence: Model, Numbers, and Falsification

Pin: `946b9ace` · Code: `TrackingService.kt` (constants at lines 229–275, evaluator at 1720–1744, listener re-register at 1752+) · Tests: `AdaptiveCadenceTest.kt` (14 JVM tests) · Script: `scripts/cadence_energy_model.py` (run it to reproduce every number below).

## 1. What the code does (state machine)

`resolveLocationInterval(isStationary, wasStationary, elapsedSinceTransitionMs, batteryPercent, isCharging)` returns one of three intervals:

| Condition (evaluated in order) | Interval |
| :--- | :--- |
| `batteryPercent ∈ [1, 15]` and not charging | 60 s (`BATTERY_SAVER_INTERVAL_MS`) |
| not stationary | 3 s (`LOCATION_INTERVAL_MS`) |
| stationary, first frame (`wasStationary == false`) | 3 s (starts debounce) |
| stationary, elapsed < 60 s | 3 s (debouncing) |
| stationary, elapsed ≥ 60 s | 30 s (`STATIONARY_INTERVAL_MS`) |

Moving → 3 s is immediate. Stationary → 30 s needs 60 s of continuous stationary estimates. `batteryPercent == 0` is deliberately outside the saver range (the `1..15` range): a 0 % read is treated as a dead/stale sensor value. Charging disables saver.

Verification: the script ports this function and checks all 14 state vectors from `AdaptiveCadenceTest.kt` (14/14 pass). The JVM suite at pin `946b9ace` has 14 tests in that file, all passing (play build XML, 0 failures). The claim ledger previously said "15 JVM tests" — corrected to 14.

## 2. Fix-rate physics

Wakeups per hour = 3,600,000 / interval_ms.

| State | Interval | Fixes/hour | Reduction vs 3 s |
| :--- | :--- | :--- | :--- |
| Moving | 3 s | 1,200 | 1× |
| Stationary (after debounce) | 30 s | 120 | 10× |
| Battery saver | 60 s | 60 | 20× |

Moving answer latency stays at 3 s because the transition back to fast is immediate.

## 3. Energy model and measured anchor

Measured baseline (`docs/battery-drain-analysis.md`, 2026-08-16): **204 mAh over 4h29m** on a 5,000 mAh SM-A037F battery, constant 3 s interval (pre-fix commit `0fadc89`).

```
t = 4 h 29 min = 4.4833 h
E_day = 204 mAh / 5000 mAh × 100 = 4.08 %
rate = 4.08 % / 4.4833 h = 0.9100 %/h
24 h = 21.84 %/day
```

Correction: the doc rounds 0.9100 to 0.9 %/h and quotes 21.6 %/day. The measurement gives **21.84 %/day**. Keep 21.84 when quoting the measurement; 21.6 is the rounded-0.9 projection.

Product assumption (clearly labelled): the 0.91 %/h splits into
- non-location overhead **0.15 %/h** (heartbeat 0.05 + watchdog 0.05 + P2P 0.05; from the component table in the battery doc), and
- location **0.7600 %/h** at 1,200 fixes/h, i.e. **0.000633 %/fix**.

Energy model [PROJECTED]: `E(interval) = 0.15 + 0.76 × (3 s / interval)` %/h. This assumes marginal cost per fix is constant, so location drain scales as 1/interval. That is the standard first-order model; it does not model a fixed GPS-lock floor. Sensitivity below bounds the overhead term.

## 4. Projected results [PROJECTED]

| Scenario | Moving | Stationary | Debounce | Total %/day |
| :--- | :---: | :---: | :---: | :---: |
| Always moving (3 s) | 21.84 | 0.00 | 0.00 | **21.84** |
| Always stationary (30 s) | 0.00 | 5.42 | 0.00 | **5.42** |
| Mixed 8 h moving + 16 h stationary, 0 transitions | 7.28 | 3.62 | 0.00 | **10.90** |
| Mixed 8 h / 16 h, 20 transitions | 7.28 | 3.62 | 0.23 | **11.12** |
| Mixed 8 h / 16 h, 50 transitions | 7.28 | 3.62 | 0.57 | **11.47** |
| Battery saver (≤15 %), always moving (60 s) | 4.51 | 0.00 | 0.00 | **4.51** |
| Battery saver, mixed 8/16 | 1.50 | 3.01 | 0.00 | **4.51** |
| Charging, mixed 8/16 (saver disabled) | 7.28 | 3.62 | 0.23 | **11.12** |

Debounce cost: each move→stationary transition spends 60 s at 3 s instead of 30 s. Extra fixes = 60/3 − 60/30 = **18 fixes** per transition → `18 × 0.000633 = 0.0114 %` per transition. 20 transitions/day adds **0.23 %/day**.

### Budget (15 %/day target)

Solve `x·0.76 + (24−x)·0.076 + 24·0.15 = 15` for moving hours `x`:

```
x = (15 − 3.60 − 1.824) / (0.76 − 0.076) = 9.576 / 0.684 = 14.00 h/day
```

- The mixed 8 h/16 h day has **3.88 %/day headroom** (11.12 vs 15).
- The device exceeds the 15 %/day budget only if it moves more than **14.0 h/day** with the current overhead assumptions.
- Battery saver (60 s) cuts the location term by another 2×; always-moving saver is 4.51 %/day.

### Sensitivity

| Overhead assumption | Mixed 8/16 daily total |
| :--- | :---: |
| 0.10 %/h | 9.92 %/day |
| 0.15 %/h (chosen) | 11.12 %/day |
| 0.25 %/h | 13.52 %/day |

The mixed-day conclusion (below 15 %/day) holds across this whole overhead range. The baseline uncertainty from the measurement itself (battery read ±0.5 %, stopwatch ±1 min) puts 0.91 %/h in **[0.796, 1.025] %/h**, i.e. 19.1–24.6 %/day for always-moving. That does not change the mixed-day conclusion much (at 1.025 %/h with 0.25 overhead, mixed total is ~14.3 %/day).

## 5. What is still unproven (must be measured)

All numbers in §4 are a model, not a field result. The single measured point was taken at 3 s on one device. It does not measure:
1. whether the 30 s and 60 s stationary rates actually reduce drain by 10× and 20× (fixed GPS-acquisition cost could make the gain smaller);
2. whether stationary detection flips falsely while moving (a false stationary lock would cause missed points, not just drain);
3. re-registration gaps when interval changes (remove + request listeners).

Falsification rules for the 48 h run (`protocol-48h-d1.md`):
- Reject the 1/interval model if measured stationary drain is > 0.40 %/h (model 0.226; allow 1.8×).
- Reject the 15 %/day claim for the mixed day if the charging-masked 24 h projection is > 15 %/day.
- Reject the debounce if a stationary dwell causes a missed geofence exit or if listener re-registrations exceed 30/h (more than 30 transitions/hour is oscillation).

## 6. Experiments to close the gap

| Experiment | Independent variable | Measurement | Success / falsification |
| :--- | :--- | :--- | :--- |
| E1: 3 s idle drain | interval 3 s, screen off, stationary, GPS on | mAh over ≥4 h | reproduce 0.91 ± 0.11 %/h |
| E2: 30 s idle drain | same, stationary locked | mAh over ≥4 h | ≤ 0.40 %/h (model 0.226) |
| E3: 60 s saver drain | battery ≤15 %, not charging | mAh over ≥2 h | ≤ 0.30 %/h (model 0.188) |
| E4: mixed day (48 h) | normal use, 60 s heartbeat log | battery %/h, masked charging | ≤ 15 %/day |
| E5: transition latency | move→stationary→move | time to 30 s, time back to 3 s, missed geofences | back to 3 s within 1 fix; 0 missed exits |

E2–E5 need the D1 device and are `[PENDING]`. E1 already exists as the 2026-08-16 measurement.
