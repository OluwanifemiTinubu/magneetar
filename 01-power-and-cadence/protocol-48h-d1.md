# 48-Hour D1 Endurance & Command-Gate Protocol

Device: Samsung SM-A037F (log Android/One UI build, battery health, ambient temp).
Pin: `946b9ace` · Model: `01-power-and-cadence/cadence-model.md` · Script: `scripts/cadence_energy_model.py`.

## 1. Design

- Duration: 48 h continuous armed run (two 24 h blocks). Block 1 = normal use; Block 2 = stationary idle (screen off, on a desk, no charging) for ≥4 h to measure the 30 s state.
- Charge to 100 % before start. Do not charge during either block; if charging is unavoidable, log `is_charging=1` and mask those rows from the drain calculation.
- The 60 s heartbeat is the primary sample: 2,880 heartbeat rows in 48 h.
- Record app-only battery use from Settings → Battery → Magneetar (mAh) and the system battery % at start/end of each block.
- Run E1/E2/E3 (see §6 of `cadence-model.md`) as sub-blocks with the `note` column set to `e1-3s`, `e2-30s`, `e3-60s`.

## 2. Required CSV columns

`ts_iso,battery_pct,is_charging,screen_on,cadence_ms,stationary_bool,accuracy_m,ack_latency_ms,armed_state,note`

- `cadence_ms` is the evaluated interval (3,000 / 30,000 / 60,000).
- `battery_pct` is the integer system value from the heartbeat.
- `armed_state` ∈ `armed`, `disarmed`, `lost`.

## 3. Analysis (fixed before data collection)

1. Mask rows with `is_charging=1` and the 10 min after charging stops (battery read lags).
2. Split by `cadence_ms`. For each state compute drain from the mAh figure:
   `rate_%h = mAh / capacity_mAh × 100 / hours`. Use the measured capacity, not the nominal 5,000 mAh.
3. Day projection: `moving_h × rate_3s + stationary_h × rate_30s + saver_h × rate_60s + 24 × overhead`. Use actual hours from the log, not the 8/16 assumption.
4. Uncertainty: battery % is quantized to 1 % and the system mAh counter to 1 mAh. Report the interval from battery-read ±0.5 % and time ±1 min. Do not quote a point estimate without it.
5. Fit check for the 1/interval model: compare measured `rate_30s/rate_3s` with the predicted location-only ratio 0.10. If the measured ratio is > 0.25, the fixed-per-fix model fails (record it as a model correction).

## 4. Falsification rules (pre-registered)

- Reject the 1/interval model if stationary drain (30 s) is > 0.40 %/h.
- Reject the "mixed day under 15 %/day" claim if the charging-masked 24 h projection is > 15 %/day.
- Reject the debounce if a stationary dwell causes missed geofence exits or if listener re-registrations exceed 30/h.
- Reject the "moving keeps 3 s" invariant if time-to-fast after leaving a stationary dwell exceeds 1 fix (3 s) or if any 3 s-spaced gap appears during movement.
- Reject the battery-saver gate if `battery_pct ∈ [1,15]`, not charging, does not yield 60 s, or if it fires while charging.

## 5. Sample-size / power note

- To distinguish 0.226 %/h (30 s model) from 0.40 %/h (falsification bound) requires a drain difference of 0.174 %/h = 8.7 mAh/h. With a ±0.5 % (±25 mAh) battery-read resolution, a 4 h block resolves ±0.125 %/h — enough to separate the two. Use ≥4 h per state.
- For the 48 h mixed run, the 15 %/day threshold is 750 mAh/day; the resolution of one 24 h reading is ±0.5 % = 0.5 %/day, so a 24 h block resolves the budget to ±0.5 %/day. Report the 48 h mean and both 24 h blocks.

## 6. Evidence files

Save raw CSV and the analysis output to this folder. Record SHA-256 with `scripts/checksum_artifacts.sh` (logs are included). Record the result in `CLAIM_LEDGER.md` as `[MEASURED]` only after the analysis script has run on the raw CSV.
