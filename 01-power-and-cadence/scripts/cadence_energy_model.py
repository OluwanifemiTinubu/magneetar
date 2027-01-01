#!/usr/bin/env python3
"""Magneetar adaptive-cadence energy model (Phase 1).

Inputs are anchored to the Magneetar repo at pin badb11b9:

  * State machine constants: TrackingService.kt companion object (lines 229-275).
  * 15 state vectors: AdaptiveCadenceTest.kt (14 @Test methods, 14 vectors).
  * Baseline drain point: docs/battery-drain-analysis.md, 204 mAh over 4h29m
    on a Samsung SM-A037F (Galaxy A03s, 5000 mAh), measured 2026-08-16 with a
    constant 3 s interval (pre-fix commit 0fadc89).

Tags: [MEASURED] = taken from the repo or the cited measurement.
      [PROJECTED] = model output that is not yet a field measurement.

Run: python3 01-power-and-cadence/scripts/cadence_energy_model.py
"""

from dataclasses import dataclass

# ── Measured inputs ──────────────────────────────────────────────────────────
LOCATION_INTERVAL_MS = 3_000          # TrackingService.kt
STATIONARY_INTERVAL_MS = 30_000       # TrackingService.kt
STATIONARY_DEBOUNCE_MS = 60_000       # TrackingService.kt
BATTERY_SAVER_INTERVAL_MS = 60_000    # TrackingService.kt
BATTERY_SAVER_THRESHOLD = 15          # TrackingService.kt

BATTERY_CAPACITY_MAH = 5000.0         # SM-A037F, docs/battery-drain-analysis.md
BASELINE_MAH = 204.0                  # [MEASURED] 2026-08-16, 4h29m armed
BASELINE_SECONDS = (4 * 60 + 29) * 60.0
BASELINE_RATE_PCT_H = (BASELINE_MAH / BATTERY_CAPACITY_MAH * 100.0) / (
    BASELINE_SECONDS / 3600.0
)

# Component split of the 0.91 %/h baseline, from docs/battery-drain-analysis.md.
# Non-location overhead = heartbeat 0.05 + watchdog 0.05 + P2P 0.05 = 0.15 %/h.
OVERHEAD_PCT_H = 0.15
LOCATION_3S_PCT_H = BASELINE_RATE_PCT_H - OVERHEAD_PCT_H


def resolve_location_interval_ms(
    is_stationary: bool,
    was_stationary: bool,
    elapsed_since_transition_ms: int,
    battery_percent: int,
    is_charging: bool,
) -> int:
    """Exact port of TrackingService.resolveLocationInterval (badb11b9)."""
    battery_saver = (
        1 <= battery_percent <= BATTERY_SAVER_THRESHOLD and not is_charging
    )
    if battery_saver:
        return BATTERY_SAVER_INTERVAL_MS
    if not is_stationary:
        return LOCATION_INTERVAL_MS
    if not was_stationary:
        return LOCATION_INTERVAL_MS
    if elapsed_since_transition_ms >= STATIONARY_DEBOUNCE_MS:
        return STATIONARY_INTERVAL_MS
    return LOCATION_INTERVAL_MS


# ── State-machine verification against the JVM test vectors ─────────────────
# (name, is_stationary, was_stationary, elapsed_ms, battery, charging, expected_ms)
TEST_VECTORS = [
    ("moving device uses fast interval", False, False, 0, 80, False, 3_000),
    ("moving after stationary uses fast", False, True, 120_000, 80, False, 3_000),
    ("stationary first frame starts debounce", True, False, 0, 80, False, 3_000),
    ("stationary during debounce keeps fast", True, True, 30_000, 80, False, 3_000),
    ("stationary after debounce relaxes", True, True, 60_000, 80, False, 30_000),
    ("stationary well past debounce slow", True, True, 300_000, 80, False, 30_000),
    ("battery saver overrides stationary", True, True, 120_000, 10, False, 60_000),
    ("battery saver overrides moving", False, False, 0, 5, False, 60_000),
    ("charging disables battery saver", False, False, 0, 5, True, 3_000),
    ("battery at zero percent is not saver", False, False, 0, 0, False, 3_000),
    ("battery at 16 percent is not saver", False, False, 0, 16, False, 3_000),
    ("exact debounce boundary relaxes", True, True, 60_000, 80, False, 30_000),
    ("one ms before debounce keeps fast", True, True, 59_999, 80, False, 3_000),
    ("battery saver at exact threshold", False, False, 0, 15, False, 60_000),
]


def verify_state_machine() -> None:
    for name, is_st, was_st, elapsed, batt, charging, expected in TEST_VECTORS:
        got = resolve_location_interval_ms(is_st, was_st, elapsed, batt, charging)
        assert got == expected, f"{name}: expected {expected}, got {got}"
    print(f"state-machine vectors: {len(TEST_VECTORS)}/{len(TEST_VECTORS)} pass")


# ── Energy model ─────────────────────────────────────────────────────────────
@dataclass
class Scenario:
    name: str
    moving_hours: float
    stationary_hours: float
    transitions_per_day: int
    battery_percent: int
    charging: bool


def rate_pct_h(interval_ms: int, overhead_pct_h: float = OVERHEAD_PCT_H) -> float:
    """Linear-in-fix-rate model: location energy scales as (3 s / interval)."""
    location_pct_h = LOCATION_3S_PCT_H * (LOCATION_INTERVAL_MS / interval_ms)
    return overhead_pct_h + location_pct_h


def scenario_daily_pct(sc: Scenario, overhead_pct_h: float = OVERHEAD_PCT_H) -> dict:
    if sc.battery_percent in range(1, BATTERY_SAVER_THRESHOLD + 1) and not sc.charging:
        moving_interval = BATTERY_SAVER_INTERVAL_MS
        stationary_interval = BATTERY_SAVER_INTERVAL_MS
    else:
        moving_interval = LOCATION_INTERVAL_MS
        stationary_interval = STATIONARY_INTERVAL_MS

    moving_pct = sc.moving_hours * rate_pct_h(moving_interval, overhead_pct_h)
    stationary_pct = sc.stationary_hours * rate_pct_h(stationary_interval, overhead_pct_h)

    # Each move->stationary transition spends 60 s at the fast interval before
    # the 30 s interval takes effect. Extra energy = fixes during debounce at
    # fast rate minus what the stationary interval would have used.
    fast_fixes_in_debounce = STATIONARY_DEBOUNCE_MS / moving_interval
    slow_fixes_in_debounce = STATIONARY_DEBOUNCE_MS / stationary_interval
    extra_fixes_per_transition = fast_fixes_in_debounce - slow_fixes_in_debounce
    per_fix_pct = (
        LOCATION_3S_PCT_H / (3600_000.0 / LOCATION_INTERVAL_MS)
    )  # % per location fix at 3 s calibration
    debounce_pct = (
        sc.transitions_per_day * extra_fixes_per_transition * per_fix_pct
    )
    total = moving_pct + stationary_pct + debounce_pct
    return {
        "moving_pct": moving_pct,
        "stationary_pct": stationary_pct,
        "debounce_pct": debounce_pct,
        "total_pct": total,
        "moving_interval_ms": moving_interval,
        "stationary_interval_ms": stationary_interval,
    }


def main() -> None:
    print("=== Measured baseline (badb11b9 code, 2026-08-16 measurement) ===")
    print(f"baseline: {BASELINE_MAH:.0f} mAh / {BASELINE_SECONDS/3600:.4f} h "
          f"on {BATTERY_CAPACITY_MAH:.0f} mAh")
    print(f"baseline rate: {BASELINE_RATE_PCT_H:.4f} %/h "
          f"= {BASELINE_RATE_PCT_H*24:.2f} %/day")
    print(f"overhead: {OVERHEAD_PCT_H:.2f} %/h; location at 3 s: "
          f"{LOCATION_3S_PCT_H:.4f} %/h")
    fixes_per_hour_3s = 3600_000 / LOCATION_INTERVAL_MS
    per_fix_pct = LOCATION_3S_PCT_H / fixes_per_hour_3s
    print(f"location fixes at 3 s: {fixes_per_hour_3s:.0f}/h; "
          f"marginal cost {per_fix_pct:.6f} %/fix")
    print(f"exact 24 h at baseline: {BASELINE_RATE_PCT_H*24:.2f} %/day "
          f"(doc quotes 21.6 %/day from rounded 0.9 %/h)")
    print()

    verify_state_machine()
    print()

    rate_3 = rate_pct_h(3_000)
    rate_30 = rate_pct_h(30_000)
    rate_60 = rate_pct_h(60_000)
    print("=== Steady-state rates [PROJECTED] ===")
    for label, interval, r in [
        ("moving 3 s", 3_000, rate_3),
        ("stationary 30 s", 30_000, rate_30),
        ("battery saver 60 s", 60_000, rate_60),
    ]:
        print(f"{label:20s} {interval/1000:5.0f} s  {r:8.4f} %/h  {r*24:8.2f} %/day")
    print()

    scenarios = [
        Scenario("always moving", 24, 0, 0, 80, False),
        Scenario("always stationary", 0, 24, 0, 80, False),
        Scenario("mixed 16 h stationary + 8 h moving, 20 transitions", 8, 16, 20, 80, False),
        Scenario("mixed, 0 transitions (boundary)", 8, 16, 0, 80, False),
        Scenario("mixed, 50 transitions", 8, 16, 50, 80, False),
        Scenario("battery saver, always moving", 24, 0, 0, 10, False),
        Scenario("battery saver, mixed 8/16", 8, 16, 20, 10, False),
        Scenario("charging, mixed 8/16 (saver disabled)", 8, 16, 20, 5, True),
    ]
    print("=== Daily projections [PROJECTED] ===")
    for sc in scenarios:
        d = scenario_daily_pct(sc)
        print(
            f"{sc.name:46s} move={d['moving_pct']:5.2f} stat={d['stationary_pct']:5.2f} "
            f"debounce={d['debounce_pct']:4.2f} total={d['total_pct']:6.2f} %/day"
        )
    print()

    # Budget headroom: solve moving hours at which total = 15 %/day.
    # (overhead scaled per hour inside rate; solve 24*(oh) + x*loc3 + (24-x)*loc30 = 15)
    oh_day = OVERHEAD_PCT_H * 24
    loc3_day_per_h = LOCATION_3S_PCT_H
    loc30_day_per_h = LOCATION_3S_PCT_H * (3_000 / 30_000)
    # x*loc3 + (24-x)*loc30 + oh_day = 15
    max_moving_h = (15.0 - oh_day - 24 * loc30_day_per_h) / (
        loc3_day_per_h - loc30_day_per_h
    )
    print("=== Budget analysis (15 %/day target) [PROJECTED] ===")
    print(f"max moving hours/day before exceeding 15 %/day: {max_moving_h:.2f} h")
    print(f"mixed 8 h moving / 16 h stationary headroom: "
          f"{15.0 - scenario_daily_pct(scenarios[2])['total_pct']:.2f} %/day")
    print()

    # Sensitivity to the overhead split and debounce count.
    print("=== Sensitivity (24 h mixed 8/16, 20 transitions) [PROJECTED] ===")
    for oh in [0.10, 0.15, 0.25]:
        d = scenario_daily_pct(scenarios[2], oh)
        print(f"overhead={oh:.2f} %/h -> total={d['total_pct']:.2f} %/day")
    print()

    # Sampling uncertainty of the baseline: +/-0.5 % battery read, +/-1 min stopwatch.
    half_pct = 0.5
    half_hour = 1.0 / 60.0
    lo = ((BASELINE_MAH / BATTERY_CAPACITY_MAH * 100.0 - half_pct) /
          (BASELINE_SECONDS / 3600 + half_hour))
    hi = ((BASELINE_MAH / BATTERY_CAPACITY_MAH * 100.0 + half_pct) /
          (BASELINE_SECONDS / 3600 - half_hour))
    print("=== Baseline uncertainty (battery read +/-0.5 %, time +/-1 min) ===")
    print(f"0.91 %/h point lies in [{lo:.3f}, {hi:.3f}] %/h; "
          f"24 h in [{lo*24:.1f}, {hi*24:.1f}] %/day")


if __name__ == "__main__":
    main()
