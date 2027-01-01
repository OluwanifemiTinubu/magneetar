# Magneetar Research Dossier

Rigorous systems-engineering and EEE research workspace for **Magneetar**, anchored to specific Git SHAs, hardware/OS builds, and falsifiable experiments.

- Source code: https://github.com/OluwanifemiTinubu/magneetar (pin `946b9ace`)
- This dossier: branch `research` of the same repository, tag `research-r1`
- Licence: see `LICENSE.md` (scripts AGPL-3.0-only; papers and data CC-BY-4.0)

## Claim Tags (Mandatory)
- `[MEASURED]` — directly observed in tests, logs, or load runs with timestamp & artifact path.
- `[PROJECTED]` — analytical/cadence/queueing model; never quote as current field reality.
- `[PENDING]` — planned or open measurement (e.g., 48 h D1 battery endurance run).
- `[SUPERSEDED]` — a true historical number or design that a newer one replaced.
- `[RESOLVED]` — a past defect fixed and covered by a test (kept for the record).

Reviewer checklist for pins, scripts, and raw data: see `REPRODUCING.md`.

## Causal Research Order
1. `01-power-and-cadence/` — Adaptive cadence (`0fadc89`), dwell-time/hysteresis math, 48 h D1 protocol.
2. `02-localization-estimation/` — `LocationFilter.kt` gating/NIS, RTT no-op bounds, device vs. viewer uncertainty.
3. `03-control-plane-security/` — Command idempotency/TTL, arming gates, One UI `onResume()`, key split.
4. `04-storage-and-reproducibility/` — ADR crosswalk, test-count & license/repo drift manifests, schema parity.
5. `05-outputs/` — LaTeX paper series (author: Tinubu Oluwanifemi Oreoluwa) and peer review.
   - `papers/paper0-overview` — programme, evidence vocabulary, headline claims.
   - `papers/paper1-adaptive-cadence` — cadence state machine, energy model, debounce finding, 48 h protocol.
   - `papers/paper2-localization-filter` — Kalman filter, outlier gates, re-anchoring, Monte Carlo results.
   - `papers/paper3-control-plane` — at-most-once replay bounds and coverage gaps.
   - `papers/paper4-storage-reproducibility` — measured tests, drift, capacity, schema parity.
   - Build all PDFs: `cd 05-outputs/papers && ./build_papers.sh`.
   - Review protocol: `05-outputs/reviews/REVIEW_PROTOCOL.md`; round 1 packet: `05-outputs/reviews/round-01/review-request.md` (sent through `ctxbridge` to Gemini, then Anara).
