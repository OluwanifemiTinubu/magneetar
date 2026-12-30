# Claim Ledger (Single Source of Truth)

| Claim / Metric | Value | Tag | Source / Caveat |
| :--- | :--- | :--- | :--- |
| Pre-fix armed drain | ~0.9%/h (~21.6%/day) | `[MEASURED -> SUPERSEDED]` | 2026-08-22 pre-`0fadc89` baseline; do not quote as current |
| Adaptive cadence target | 3s moving / 30s stat / 60s <=15% (~13%/day) | `[PROJECTED]` | Awaiting 48 h D1 field run |
| Cadence unit tests | 15 JVM tests (`AdaptiveCadenceTest`) | `[MEASURED]` | Check current CI artifact |
| Report v1.4.0 test total | 573+ (400 BE, 173 FE, 25+ JVM) | `[MEASURED -> DRIFT]` | Reconcile with README badge (`817+241`) & `653` note[cite: 32] |
| Single-host ceiling | ~2k–3k devices (~1.5k comfort) | `[MEASURED]` | 16-core / 4-worker rig; PG adapter missing 6/20 tables in §14[cite: 33, 37] |
| Repo / license | Reconcile `Oluwanifemi-engineer` vs `OluwanifemiTinubu`; BSL 1.1 vs AGPL-3.0 | `[DRIFT]` | Audit before external submission[cite: 10, 14] |
