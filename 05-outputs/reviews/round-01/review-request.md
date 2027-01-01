# Round 1 Review Request — Magneetar Research Paper Series

**To:** Gemini (Reviewer A), then Anara (Reviewer B)
**From:** Buffy, technical editor, on behalf of author Tinubu Oluwanifemi Oreoluwa
**Date:** 2026-12-31
**Pin:** `badb11b9` on `main` (repo `OluwanifemiTinubu/magneetar`)
**Workspace:** `/home/oluwanifemi/Projects/Research/Magneetar_Research`

## What to review

Five LaTeX papers are in `05-outputs/papers/` (source `.tex`, built `.pdf`):

| ID | File | Pages | Topic |
| :--- | :--- | :---: | :--- |
| P0 | `paper0-overview.tex` / `.pdf` | 3 | Programme overview and headline claims |
| P1 | `paper1-adaptive-cadence.tex` / `.pdf` | 6 | Adaptive location cadence and energy model |
| P2 | `paper2-localization-filter.tex` / `.pdf` | 6 | Kalman filter, outlier gates, re-anchoring |
| P3 | `paper3-control-plane.tex` / `.pdf` | 5 | At-most-once command replay bounds and gaps |
| P4 | `paper4-storage-reproducibility.tex` / `.pdf` | 5 | Test inventory, drift, capacity, schema parity |

Shared files: `magstyle.sty`, `references.bib`, `build_papers.sh`.
Evidence: `CLAIM_LEDGER.md`, `00-provenance/`, and the scripts under
`01-power-and-cadence/`, `02-localization-estimation/`,
`03-control-plane-security/`, `04-storage-and-reproducibility/`.

## The claims most in need of scrutiny

1. **P1 energy model.** `E(I)=0.15+0.76*(3/I)` %/h is projected from one
   measured anchor (204 mAh / 4h29m / 5000 mAh = 0.9100 %/h). Is the
   arithmetic right? Is the overhead split reasonable? Are the sensitivity
   and uncertainty bounds correct?
2. **P1/P2 debounce finding.** The simulation shows the filter's stationary
   flag never holds for 20 consecutive 3 s fixes under 2.5–8 m Gaussian
   jitter. Check the simulation design: 20 trials per sigma, seed 20261231,
   production `LocationFilter.kt` compiled. Is the interpretation too strong?
   Is the i.i.d. noise model a fair first test?
3. **P2 filter math.** Verify the state/F/Q/H equations, the χ²₂ survival
   value `e^-12.5 = 3.73e-6`, the coast clamp logic, and the re-anchor rules.
   Check the Monte Carlo tables against `raw_filter_sim.jsonl`.
4. **P3 replay model.** Verify Eqs. (1) and (2), the 60 min retention vs
   24 h `lost_mode` TTL gap, and the Monte Carlo agreement. Verify the two
   code-inspection claims: FCM/SMS/P2P paths skip `recentCommands.statusOf`;
   the poll interval is 30 s while some comments say 10 s.
5. **P4 capacity.** The capacity table is from an archived 2026-08-22 load
   test, not the current pin. Check that the paper does not overclaim. Check
   the test counts and the drift table against the commands listed.

## How to review

1. Read each PDF. Use the review form in `05-outputs/reviews/REVIEW_PROTOCOL.md`.
2. Rate soundness, novelty, clarity, reproducibility (1–5). List fatal, major,
   and minor points. List claims to re-check with `file:line`.
3. Add your review to the `ctxbridge` findings (MCP `append_findings`), or
   give it to the author to paste back with `ctxbridge findings pull`.
4. Gemini: forward this package and your review to Anara, and ask Anara to
   add an independent review through the same bridge.
5. Buffy will copy both reviews into `05-outputs/reviews/round-01/reviews/`
   and record each change in the response letter.

## What is not ready yet

- The 48 h D1 battery run is **PENDING** (needs the physical device).
- Field traces for NIS/innovation whiteness are **PENDING**.
- The PostgreSQL adapter is not wired into routes and has no load test.
- The two P3 gaps have proposed fixes but no implementation test yet.

Reviewers should treat these as open items, not defects, and check that the
papers label them honestly.
