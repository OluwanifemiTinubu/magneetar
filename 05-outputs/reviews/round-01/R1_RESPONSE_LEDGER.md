# Round 1 Response & Revision Ledger — Magneetar Research Series

**Author:** Tinubu Oluwanifemi Oreoluwa
**Editor:** Buffy
**Series Pin:** `badb11b9` on `main` (`OluwanifemiTinubu/magneetar`)
**Date:** 2026-12-31
**Policy:** Every file-grounded review finding (Gemini + Anara) is mapped to an
explicit verification, edit, or open item before Round 2. Point-by-point
answers are in `RESPONSE_TO_REVIEWERS.md`.

## 1. Status Matrix

| Paper | Gemini R1 | Anara R1 | Response status |
| :--- | :--- | :--- | :--- |
| P0 (`paper0-overview`) | Minor revision (4) | Minor revision (4, notes only) | Done: repo, licence, ADR cross-ref, capacity date, baseline [MEASURED -> SUPERSEDED]. Affiliation needs author confirmation. |
| P1 (`paper1-adaptive-cadence`) | Major revision (3) | Minor revision (4, notes only) | Done: identifiability caveat, 0/80 -> 3.7 % 95 % bound, harness scope, wakelock protocol, 1181 overlapping windows, 13.67 %/day worst case, 0.76 %/h stated. |
| P2 (`paper2-localization-filter`) | Minor revision (4) | Minor revision (4, notes only) | Done: 100-trial seed sweep (19/100 lockout), exact re-anchor trigger, gate-reset [PENDING], single clean Table 1, non-independent gates, verbatim commands. |
| P3 (`paper3-control-plane`) | Minor revision (4) | Minor revision (4, grounded file) | Done: refresh policy verified, model + table + Gap 1 revised, SMS two models, raw JSONL archived, table layout fixed. |
| P4 (`paper4-storage-reproducibility`) | Minor revision (4) | Minor revision (4, notes only) | Done: ADR placeholders, audit guard, SHA256SUMS scope + exclusions, Postgres gate. |

## 2. Anara R1 action items (P3)

1. **MAJOR 1 — refresh semantics.** VERIFIED in code: `remember` re-dates
   (`RecentCommandTracker.kt:58-61`); `ackCommand` calls it before every POST
   (`TrackingService.kt:2371`); test `re-remembering refreshes the window`
   pins it. Eq. (2) is now labelled a no-refresh bound; actual refresh policy
   gives E[N] = 1 with continuous 30 s polling. Gap 1 restated as a poll outage
   > 60 min while pending (up to 24 executions at 61 min gaps).
2. **MAJOR 2 — SMS guessing model.** Both models stated (without replacement
   1.18e6 years; independent 2.35e6 years at 365 d/yr).
3. **MAJOR 3 — raw MC archive.** `03-control-plane-security/raw_command_replay.jsonl`
   written by the model (36 cells, histograms, seed 20261231), hashed, cited.
4. **MINOR 1–5.** `Max` column defined; Table 1 reflowed + caption explains the
   SMS-relay row; `hyphenat`/`emergencystretch` added; cadence/filter counts
   dropped from P3 §5; 365-day year stated; stale 10 s comments named.

## 3. Gemini R1 action items

- **P0:** affiliation/repo/licence now explicit; ADR placeholders cross-ref to
  P4; capacity archive date stated.
- **P1:** (0.15, 0.76) unidentifiable from one anchor; 0/80 bounded to the
  i.i.d. harness with rule-of-three 3.7 % upper bound; capture/wakelock rows
  excluded in the 48 h protocol.
- **P2:** seed sweep 5 seeds x 20 trials = 100 walk trials, lockout 19/100
  (95 % CI 12.5–27.8 %), accepted outlier 27/100; exact trigger cited; proposed
  gate reset [PENDING]; LocationFilterTest 18 vs 222 clarified.
- **P3:** late `lost_mode` replay consequence and `MT_DEVICE_KEY`/fingerprint
  adoption boundary documented; poll wording fixed; tracker persistence noted.
- **P4:** ADR placeholders + audit guard in protocol; SHA256SUMS exclusions
  listed; Postgres wiring gate = parity 4/4 + Postgres load test [PENDING].

## 4. Open items (not defects)

- 48 h D1 battery run (needs the physical device).
- Field traces for filter NIS and innovation whiteness.
- Postgres routing and load test.
- Implementation and tests for the two P3 gaps (retention >= max TTL; tracker
  check inside `handleCommand`).
- Author confirmation of the affiliation string (inferred from git email).
- Re-check round (R2) by Gemini and Anara.
