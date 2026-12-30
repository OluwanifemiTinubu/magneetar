# Magneetar Research Dossier

Rigorous systems-engineering and EEE research workspace for **Magneetar** (`~/Projects/magneetar`), anchored to specific Git SHAs, hardware/OS builds, and falsifiable experiments.

## Claim Tags (Mandatory)
- `[MEASURED]` — directly observed in tests, logs, or load runs with timestamp & artifact path.
- `[PROJECTED]` — analytical/cadence/queueing model; never quote as current field reality.
- `[PENDING]` — planned or open measurement (e.g., 48 h D1 battery endurance run).
- `[RETIRED]` / `[SUPERSEDED]` — explicitly closed or replaced design (e.g., covert stealth, SQLite-only assumption).

## Causal Research Order
1. `01-power-and-cadence/` — Adaptive cadence (`0fadc89`), dwell-time/hysteresis math, 48 h D1 protocol.
2. `02-localization-estimation/` — `LocationFilter.kt` gating/NIS, RTT no-op bounds, device vs. viewer uncertainty.
3. `03-control-plane-security/` — Command idempotency/TTL, arming gates, One UI `onResume()`, key split.
4. `04-storage-and-reproducibility/` — ADR crosswalk, test-count & license/repo drift manifests, schema parity.
5. `05-outputs/` — IEEE/contest paper draft, scholarship/transfer blocks, `docs/INDEX.md` handoff.
