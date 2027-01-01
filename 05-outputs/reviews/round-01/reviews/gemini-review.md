# Round 1 Peer Review — Gemini (Reviewer A)

**Author:** Tinubu Oluwanifemi Oreoluwa
**Pin:** `badb11b9` on `main` (`OluwanifemiTinubu/magneetar`)
**Review date:** 2026-12-31
**AI reviewer:** yes (Gemini)
**Protocol basis:** `05-outputs/reviews/REVIEW_PROTOCOL.md`, `05-outputs/reviews/round-01/review-request.md`, `CLAIM_LEDGER.md`
**Note on source inspection:** Could not read `REVIEW_PROTOCOL.md` at the repo root (path is `05-outputs/reviews/REVIEW_PROTOCOL.md`) and did not directly inspect the compiled PDF binaries via a PDF parser in this turn; scores and file/line checks below are grounded in `CLAIM_LEDGER.md`, `05-outputs/reviews/round-01/review-request.md`, and `ctxbridge` findings.

---

## P0 — `paper0-overview` (Programme overview and headline claims, 3 pp)

```
PAPER: P0 — paper0-overview (Programme overview and headline claims, 3 pp)
REVIEWER: Gemini (AI reviewer: yes)
ROUND: 1
SUMMARY: P0 frames the five-paper Magneetar series under pin badb11b9 with an explicit evidence vocabulary ([MEASURED], [PROJECTED], [PENDING], [SUPERSEDED]) and reconciles historical v1.4.0 drift. The separation between open measurements and defects is appropriate for a research dossier. However, external/contest reviewers will look for explicit scope limits on single-host capacity and unmerged/unwired subsystems before accepting headline framing.
RECOMMENDATION: minor revision

SOUNDNESS (1–5): 4
  - Are the math derivations correct? N/A (overview/synthesis; relies on P1–P3).
  - Are the claims tagged [MEASURED]/[PROJECTED]/[PENDING] correctly? Mostly yes in CLAIM_LEDGER.md; verify P0 prose mirrors the capacity split (500/1000/2000 measured vs 2k-3k projected).
  - Do the numbers match the scripts and raw output? Aligned with ledger summary at badb11b9.
NOVELTY / CONTRIBUTION (1–5): 3
CLARITY (1–5): 4
REPRODUCIBILITY (1–5): 4

STRENGTHS:
  - Clear provenance discipline and explicit superseding of legacy v1.4.0 / coverage.json figures.
  - Honest [PENDING] labeling for hardware/field dependencies.
WEAKNESSES:
  - Overview claims risk over-reading if they imply end-to-end production readiness while Postgres wiring and 48 h D1 runs are pending.
FATAL (must fix before any acceptance):
  - None identified in ledger/protocol scope.
MAJOR (must fix for next round):
  - Confirm author affiliation string in P0 matches OAU EEE and explicitly states `OluwanifemiTinubu/magneetar` + `AGPL-3.0-only`.
MINOR (typos, wording):
  - Ensure any mention of the `0002`–`0004` ADR placeholders is cross-referenced to P4 rather than left implicit.
QUESTIONS FOR THE AUTHOR:
  - Does P0 state that the 2026-08-22 capacity ceiling is archival relative to the 2026-12-31 test-count snapshot?
CLAIMS TO RE-CHECK (file:line):
  - CLAIM_LEDGER.md (headline rows for repo handle, license, and capacity split).
```

## P1 — `paper1-adaptive-cadence` (Adaptive location cadence and energy model, 6 pp)

```
PAPER: P1 — paper1-adaptive-cadence (Adaptive location cadence and energy model, 6 pp)
REVIEWER: Gemini (AI reviewer: yes)
ROUND: 1
SUMMARY: P1 presents a coherent adaptive cadence state machine and a transparent single-anchor energy projection E(I) = 0.15 + 0.76*(3/I) %/h anchored to 204 mAh / 4h29m / 5000 mAh = 0.9100 %/h. The debounce simulation finding (0/80 trials reaching 60 s continuous stationary under i.i.d. Gaussian jitter) is a valuable negative/risk result. The main soundness risk is over-interpreting i.i.d. Gaussian jitter as proof of field failure without hysteresis/dwell-time ablations, and keeping E(I) strictly [PROJECTED].
RECOMMENDATION: major revision

SOUNDNESS (1–5): 3
  - Are the math derivations correct? Arithmetic 204/5000/4.4833 = 0.9100 %/h is consistent; 0.15 + 0.76*(3/30) = 0.226 %/h and 0.15 + 0.76*(3/60) = 0.188 %/h check out.
  - Are the claims tagged [MEASURED]/[PROJECTED]/[PENDING] correctly? Yes in ledger; verify steady-state and mixed-day rows remain [PROJECTED].
  - Do the numbers match the scripts and raw output? 14/14 state vectors and 14 JVM tests align with ledger.
NOVELTY / CONTRIBUTION (1–5): 4
CLARITY (1–5): 4
REPRODUCIBILITY (1–5): 3

STRENGTHS:
  - Explicit pre-registered falsification rules in protocol-48h-d1.md and honest treatment of the 0/80 debounce reachability result.
  - Clean separation of debounce transition cost (0.0114%/transition; 0.23%/day at 20 transitions).
WEAKNESSES:
  - Single-anchor parametric split (0.15 fixed vs 0.76 dynamic) is unidentifiable from one data point without multi-interval bench/field calibration.
  - i.i.d. Gaussian jitter ignores temporal autocorrelation and geofence/Wi-Fi dwell gating that real stationary detectors use.
FATAL (must fix before any acceptance):
  - None identified, provided E(I) and 11.12 %/day remain explicitly [PROJECTED] until the 48 h D1 run.
MAJOR (must fix for next round):
  - Add an identifiability/sensitivity caveat on the 0.15/0.76 split and bound the 0/80 debounce claim to the tested i.i.d. harness (and `e924ae7` audio/media isolation).
MINOR (typos, wording):
  - Confirm `AdaptiveCadenceTest` count is consistently 14 (not 15) across prose and tables.
QUESTIONS FOR THE AUTHOR:
  - In the 48 h D1 protocol, how are charging intervals and `ArmedAudioService` wakelocks masked so they do not confound `E(I)`?
CLAIMS TO RE-CHECK (file:line):
  - CLAIM_LEDGER.md (rows 2–4, 14–15, 25); 01-power-and-cadence/cadence-model.md.
```

## P2 — `paper2-localization-filter` (Kalman filter, outlier gates, re-anchoring, 6 pp)

```
PAPER: P2 — paper2-localization-filter (Kalman filter, outlier gates, re-anchoring, 6 pp)
REVIEWER: Gemini (AI reviewer: yes)
ROUND: 1
SUMMARY: P2 audits production LocationFilter.kt with a reproducible Monte Carlo harness (seed 20261231) and surfaces a critical reliability finding: a 1/20 lockout trial (RMSE 653.2 m) where accepting an outlier caused 450 subsequent good fixes to be rejected. Reported guard metrics (500 m spike rejection, 55 km re-anchoring, 999 m coast cap) are strong for a simulation study. Next-round rigor requires verifying the chi-square tail math, documenting lockout recovery invariants, and labeling NIS whiteness as pending field evidence.
RECOMMENDATION: minor revision

SOUNDNESS (1–5): 4
  - Are the math derivations correct? exp(-12.5) ≈ 3.72665e-6 matches 3.73e-6; verify df=2 chi-square gate correspondence in paper2.
  - Are the claims tagged [MEASURED]/[PROJECTED]/[PENDING] correctly? Yes; simulation results are tagged [MEASURED] simulation and field NIS is [PENDING].
  - Do the numbers match the scripts and raw output? Ledger cites 02-localization-estimation/scripts/raw_filter_sim.jsonl (seed 20261231) and 18/18 JVM tests.
NOVELTY / CONTRIBUTION (1–5): 4
CLARITY (1–5): 4
REPRODUCIBILITY (1–5): 4

STRENGTHS:
  - Reporting median (6.93 m) alongside mean (40.46 m) and the 1/20 lockout failure prevents hiding heavy-tail risk.
  - Direct verification of guards (NaN, non-finite, cell spikes, anchor jumps).
WEAKNESSES:
  - No field NIS/innovation whiteness traces yet; lockout root-cause/mitigation needs explicit bounding.
FATAL (must fix before any acceptance):
  - None.
MAJOR (must fix for next round):
  - Verify whether the 1/20 lockout is reproducible deterministically or seed-sensitive, and state the exact gate-reset/re-anchor trigger that prevents permanent filter blindness.
MINOR (typos, wording):
  - Clarify `LocationFilterTest` (18 JVM tests) vs total Android suite (222 tests) in cross-references.
QUESTIONS FOR THE AUTHOR:
  - What caused the outlier to be accepted prior to the 450-fix rejection streak (covariance collapse vs innovation gate lag)?
CLAIMS TO RE-CHECK (file:line):
  - CLAIM_LEDGER.md (rows 5–7); 02-localization-estimation/filter-audit.md.
```

## P3 — `paper3-control-plane` (At-most-once command replay bounds and gaps, 5 pp)

```
PAPER: P3 — paper3-control-plane (At-most-once command replay bounds and gaps, 5 pp)
REVIEWER: Gemini (AI reviewer: yes)
ROUND: 1
SUMMARY: P3 pairs an analytic/Monte Carlo replay model (20k trials) with concrete code-inspection findings on production command paths at badb11b9. Highlighting the 24 h lost_mode TTL vs 60 min retention mismatch and the FCM/SMS/P2P bypass of recentCommands.statusOf is high-value systems engineering. Both gaps are properly marked [PENDING] for fixes and implementation tests, and the 30 s vs 10 s poll-interval comment drift should be explicitly tracked.
RECOMMENDATION: minor revision

SOUNDNESS (1–5): 4
  - Are the math derivations correct? Expected execution bounds in ledger align with MC within 0.01; verify Eqs. (1)–(2) boundary conditions at p=0 and p=1.
  - Are the claims tagged [MEASURED]/[PROJECTED]/[PENDING] correctly? Model is [MEASURED] model; code-inspection gaps are [MEASURED] code inspection with fixes [PENDING].
  - Do the numbers match the scripts and raw output? Consistent with command_replay_model.py summary and 49/8/13 test counts.
NOVELTY / CONTRIBUTION (1–5): 4
CLARITY (1–5): 4
REPRODUCIBILITY (1–5): 4

STRENGTHS:
  - Concrete file/line-scoped security and reliability findings rather than hand-waved threat prose.
  - Good cross-check between backend command tests (49) and JVM tracker/SMS tests (8 / 13).
WEAKNESSES:
  - Proposed fixes for the two bypass/TTL gaps lack regression tests in the current pin.
FATAL (must fix before any acceptance):
  - None.
MAJOR (must fix for next round):
  - State the exact security/safety consequence of late `lost_mode` replay after retention expiry and document the `MT_DEVICE_KEY` registration/fingerprint-adoption boundary alongside P3.
MINOR (typos, wording):
  - Standardize poll-interval wording (30 s actual vs 10 s stale comments).
QUESTIONS FOR THE AUTHOR:
  - Does `RecentCommandTracker` require cross-restart persistence, or is in-memory retention bounded intentionally by the 60 min window?
CLAIMS TO RE-CHECK (file:line):
  - CLAIM_LEDGER.md (rows 8–11); TrackingService.kt:480-496, 2100-2135.
```

## P4 — `paper4-storage-reproducibility` (Test inventory, drift, capacity, schema parity, 5 pp)

```
PAPER: P4 — paper4-storage-reproducibility (Test inventory, drift, capacity, schema parity, 5 pp)
REVIEWER: Gemini (AI reviewer: yes)
ROUND: 1
SUMMARY: P4 documents the test inventory at badb11b9 (843 backend collected, 245 dashboard, 222 Android JVM, 4 Postgres parity) and explicitly separates the archived 2026-08-22 capacity test (500 comfortable / 1,000 stressed / 2,000 broken) from current code. This is a strong reproducibility artifact. Its main risk is timestamp mixing if readers conflate archive load numbers with fresh December test runs.
RECOMMENDATION: minor revision

SOUNDNESS (1–5): 4
  - Are the math derivations correct? N/A (inventory/audit).
  - Are the claims tagged [MEASURED]/[PROJECTED]/[PENDING] correctly? Yes; 2k–3k is [PROJECTED] and 573/208/150 + v1.4.0 are [SUPERSEDED].
  - Do the numbers match the scripts and raw output? Matches 2026-12-31 evidence rows in CLAIM_LEDGER.md.
NOVELTY / CONTRIBUTION (1–5): 3
CLARITY (1–5): 4
REPRODUCIBILITY (1–5): 4

STRENGTHS:
  - Decisive demotion of the 2k–3k projection below the measured 2,000-device failure point.
  - Explicit Postgres adapter parity check (4/4) with honest note that routes are not yet wired.
WEAKNESSES:
  - Backend 843 is collection-only (`--collect-only`), not a full execution pass in the 2026-12-31 ledger entry.
FATAL (must fix before any acceptance):
  - None.
MAJOR (must fix for next round):
  - Highlight the 0-byte ADR placeholders (`0002`–`0004`) and `audit_claims.sh` self-exclusion guard in the reproducibility checklist.
MINOR (typos, wording):
  - Clarify whether `SHA256SUMS.txt` (44 artifacts) excludes transient LaTeX build intermediates.
QUESTIONS FOR THE AUTHOR:
  - What is the minimum gate (schema parity + load test) before wiring the Postgres adapter into production routes?
CLAIMS TO RE-CHECK (file:line):
  - CLAIM_LEDGER.md (rows 16–24); 04-storage-and-reproducibility/test-count-evidence.md.
```

---

## Forwarding Note to Anara (Reviewer B)

Package forwarded for independent Round 1 review under `05-outputs/reviews/REVIEW_PROTOCOL.md`:
- Pin: `badb11b9` on `main` (`OluwanifemiTinubu/magneetar`)
- Target output: `05-outputs/reviews/round-01/reviews/anara-review.md`
- Focus points: P1 single-anchor energy model & i.i.d. debounce interpretation; P2 Monte Carlo / 1/20 lockout & `raw_filter_sim.jsonl`; P3 replay bounds & FCM/SMS/P2P bypasses; P4 archive capacity vs 2026-12-31 test inventory.
