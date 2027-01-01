# Localization & Estimation Audit (`LocationFilter.kt`)

Pin: `946b9ace` · Code: `android-app/app/src/main/java/com/magneetar/app/LocationFilter.kt` · Tests: `LocationFilterTest.kt` (18 JVM tests) · Harness: `scripts/sim/FilterSim.kt`, `scripts/sim/run_filter_sim.sh`, `scripts/analyse_filter_sim.py` · Paper: `05-outputs/papers/paper2-localization-filter.tex`.

## Method

The production filter is pure Kotlin (no Android imports), so it is compiled
directly on the JVM with a Monte Carlo harness. 20 trials per scenario, seed
`20261231`. Raw output: `scripts/raw_filter_sim.jsonl`. Run
`./scripts/sim/run_filter_sim.sh` to reproduce, then `python3 scripts/analyse_filter_sim.py`.
Seed sweep (R1 response): five independent seeds `30000031, 40000031, 50000031,
60000031, 70000031` × 20 trials (100 walk trials), set with `FILTER_SIM_SEED`
and `FILTER_SIM_OUT`; raw output `scripts/raw_filter_sim_seeds.jsonl`. Default
run (no env vars) reproduces `raw_filter_sim.jsonl` byte-for-byte.

## Measured results (simulation on production code) `[MEASURED]`

| Scenario | Result |
| :--- | :--- |
| A: walk 1.4 m/s, σ=5 m, 5 % multipath 100–500 m | Raw RMSE 70.36 ± 5.51 m; filtered median RMSE 6.93 m (mean 40.46 ± 144.29 m, heavy tail); median p95 12.09 m |
| A: outlier accounting (seed 20261231) | 58.45 ± 7.30 injected per trial; mean 0.25 accepted; 3/20 trials accepted ≥1; 1/20 lockout trial (RMSE 653.2 m, 450 good fixes rejected) |
| A: seed sweep (100 trials) | Accepted ≥1 outlier 27/100; lockout (≥100 good fixes rejected) 19/100 = 19 % (95 % Wilson CI 12.5–27.8 %); median filtered RMSE 6.96 m (6.87 m outside lockout); mean 124.0 m; lockout RMSE 87–960 m, up to 1019 rejected good fixes |
| B: parked, σ=5 m | Raw RMSE 7.075 ± 0.081 m → filtered 6.490 ± 0.073 m (−8.3 %); p95 12.218 → 11.221 m; reported accuracy 4.756 m; stationary-flag fraction 0.302 ± 0.014 |
| C: lying first fix 55 km | Re-anchor at fix index 2 (6.0 s) in 20/20; post-anchor RMSE 10.42 ± 0.28 m at σ=8.5 m |
| D: GPS denied 16 min, far network + 5 % NaN | Max reported accuracy 999.0 m (clamp, 20/20); final position error 11.11 ± 7.10 m; 15.3 ± 3.2 NaN fixes per trial all rejected; 0 non-finite outputs |
| E: single 500 m cell spike | Rejected 20/20; position shift 3.27 ± 4.14 m |
| F: parked stationary-flag runs | Flag fraction 0.236–0.466; longest run 3.75–6.95 fixes (max 9 = 27 s); 0/80 trials reach 20 consecutive fixes (the 60 s cadence debounce) |

## Analytical checks

- χ²₂ gate at 25: `Pr(d² > 25) = e^-12.5 = 3.73e-6` per valid fix.
- Speed gate 45 m/s rejects a residual above 135 m at 3 s.
- Equirectangular local metres: < 0.1 % over a few km.
- Re-anchor guard: filter-accuracy > 200 m or two agreeing GPS-class fixes within 100 m, more than 2 km from anchor.

## Open failure mode `[MEASURED]`

In 1/20 walk trials (and 19/100 in the five-seed sweep) an accepted multipath
outlier shifted the filter, and subsequent truthful fixes were rejected by the
25 gate while the offset stayed below the 2 km re-anchor distance
(`reanchorMinDistanceM = 2000`). The current re-anchor trigger requires a
rejected GPS-class fix ≥ 2 km from the anchor AND (filter sigma > 200 m OR two
agreeing far fixes within 100 m) (`LocationFilter.kt:75-83, 348-374`); none of
these fires for a sub-2 km lockout, so the filter stays blind. Hypothesis (P2,
`[PENDING]`): add a gate-reset / re-anchor rule after k ≥ 3 consecutive
agreeing GPS-class rejections (within 100 m of each other), then re-run the
100-trial sweep.

## Pending `[PENDING]`

- Field traces for NIS and innovation whiteness.
- p95 error by regime (outdoor/indoor/RTT no-op).
- Viewer-vs-device uncertainty separation (display).

## Tests `[MEASURED]`

`LocationFilterTest`: 18 tests, 0 failures (`testPlayDebugUnitTest`, 2026-12-31).
