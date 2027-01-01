# Round 1 Response to Reviewers — Magneetar Research Series

**Author:** Tinubu Oluwanifemi Oreoluwa
**Editor:** Buffy
**Series pin:** `badb11b9`
**Date:** 2026-12-31
**Inputs:** `reviews/gemini-review.md` (Reviewer A), `reviews/anara-review.md` (Reviewer B)

Every point below maps to a change in the paper, a verification in the code, or
an explicit open item. Papers were rebuilt with `05-outputs/papers/build_papers.sh`.

## Reviewer B (Anara) — Paper 3

### MAJOR 1 — Record-refresh semantics vs Eq. (2)  [RESOLVED, paper revised]

Anara asked whether a re-ack refreshes the stored timestamp. Verified at pin
`badb11b9`:

- `RecentCommandTracker.remember()` overwrites the entry with `nowMs()`
  (`RecentCommandTracker.kt:58-61`). Its doc says re-recording refreshes the
  timestamp.
- `ackCommand` calls `recentCommands.remember(id, status)` before every network
  attempt (`TrackingService.kt:2371`), including the re-ack path in the poll
  loop (`TrackingService.kt:2116-2124`).
- An existing JVM test pins this: `RecentCommandTrackerTest`, test
  `re-remembering refreshes the window` (test 4 of 8).

So the R1 draft's Eq. (2) was a **no-refresh bound**, not the behaviour of the
code. Changes:

- §2.3 now states the refresh semantics, with file:line and the test name.
- §4 defines two policies: *no-refresh* (Eq. 2, hypothetical bound) and
  *refresh* (Eq. 3, actual code). With a continuous 30 s poll, E[N] = 1 for
  every class and every p.
- A re-execution requires a poll gap longer than R = 60 min while pending. The
  model adds a 61 min poll-gap policy: `lost_mode` p=1 gives 24 executions
  (K = floor(1440/61) = 23, so 24 polls); p=0.5 gives 2.00. The 5 and 30 min
  classes stay at 1.
- Gap 1 is restated: TTL > retention matters only via poll outages longer than
  retention. The fix (retention >= max TTL) still closes it, because any
  outage a command can survive (gap < T) is then shorter than R.
- Abstract, Table 2, invariant, threats, conclusion and `CLAIM_LEDGER.md` are
  aligned. No JVM test was added because the behaviour is already pinned; the
  paper now cites that test.

### MAJOR 2 — SMS guessing model  [RESOLVED, paper revised]

Both models are now stated: without replacement, mean guesses (2^32+1)/2, so
2^32/(2*5) ≈ 4.3e8 days ≈ 1.18e6 years at 365 d/yr; independent guesses,
2^32/5 ≈ 8.6e8 days ≈ 2.35e6 years. The safety conclusion is unchanged.

### MAJOR 3 — Archive raw MC output  [RESOLVED]

`03-control-plane-security/scripts/command_replay_model.py` now writes
`03-control-plane-security/raw_command_replay.jsonl` (36 cells: policy, TTL,
p, trials, seed, analytic, MC mean, MC max, histogram). It is hashed in
`00-provenance/SHA256SUMS.txt` and referenced in §4 and §7.

### MINOR 1–5  [RESOLVED]

1. Table 2 now defines the `Max` column (Monte Carlo maximum over 20,000
   trials for the 61 min poll-gap policy).
2. Table 1 was reflowed with `p{}` columns and the caption explains that the
   SMS-relay row is the 24 h `expires_at` set when the delivery channel is SMS
   (`dashboard_commands.py:85-90`). `magstyle.sty` now loads `hyphenat` with
   `htt` and sets `emergencystretch`, so long `\texttt` paths break instead of
   overflowing. Table 2 uses `\footnotesize`.
3. §5 no longer repeats the cadence and filter test counts; it points to
   Papers 1 and 2.
4. The 365-day year assumption is stated for both SMS figures.
5. Stale "10 s" comment locations are named: `RecentCommandTracker.kt:11,16-17`
   and `TrackingService.kt:2071,2103,2111,2307,2332`.

### Questions

1. Invariant: revised to "consecutive poll gaps <= R" under the actual refresh
   policy, with TTL <= R kept as the outage condition (see MAJOR 1).
2. OfflineOutbox: added to threats. The outbox flushes before the next poll;
   the model does not simulate the flush and is conservative in that direction.
3. SMS relay row: it is a real distinct row, not a rendering merge. The server
   sets `expires_at` to 24 h when `delivery_channel == "sms"`.
4. "Within 0.01": per cell for seed 20261231; at p = 0.5 the 20k Monte Carlo
   standard error is about 0.01, so the agreement is seed-dependent. Stated in §4.

## Reviewer A (Gemini)

### P0 (minor revision)

- **MAJOR affiliation/repo/licence.** P0 now states the author string
  (Department of Electronic and Electrical Engineering, Obafemi Awolowo
  University), repository `OluwanifemiTinubu/magneetar`, and licence
  `AGPL-3.0-only`. The affiliation string is inferred from the git email; the
  author still needs to confirm or correct it (editor note, not yet answered).
- **MINOR ADR placeholders.** P0 now cross-refers the 0-byte ADR placeholders
  (0002–0004) to Paper 4.
- **Question capacity date.** P0 now says the capacity row is the archived
  2026-08-22 load test and the test totals are from 2026-12-31.

### P1 (major revision)

- **MAJOR identifiability.** §3 now states that (0.15, 0.76) is not identifiable
  from one anchor and that a second anchor at 30 s or 60 s is [PENDING]. Threats
  repeat this.
- **MAJOR 0/80 bound.** The debounce result is bound to the tested i.i.d.
  Gaussian harness, with the rule-of-three one-sided 95 % upper bound of 3.7 %
  per trial, and notes that correlated errors and geofence/Wi-Fi gating are not
  modelled. E(I) and 11.12 %/day remain [PROJECTED].
- **MINOR test count.** AdaptiveCadenceTest is 14 in prose and tables.
- **Question charging/wakelocks.** The 48 h protocol masks charging rows and
  10 min after charging stops, and now logs any audio/media capture command and
  wakelock in `note`, excluding those rows from the cadence rate. Pin `badb11b9`
  includes `e924ae7` (audio capture isolation).

### P2 (minor revision)

- **MAJOR seed sensitivity and trigger.** New five-seed sweep (100 trials:
  seeds 30000031, 40000031, 50000031, 60000031, 70000031): lockout (>=100 good
  fixes rejected) occurs in 19/100 = 19 % (95 % Wilson CI 12.5–27.8 %); at least
  one outlier accepted in 27/100; median filtered RMSE 6.96 m. The 1/20 figure
  was seed-dependent and understated the rate. Raw:
  `02-localization-estimation/scripts/raw_filter_sim_seeds.jsonl`. The current
  re-anchor trigger is stated exactly (`reanchorMinDistanceM=2000` plus filter
  sigma > 200 m or two agreeing far fixes within 100 m) and the proposed
  gate-reset rule after three agreeing GPS-class rejections is [PENDING].
- **MINOR** LocationFilterTest 18 is now marked as a subset of the 222 Android
  JVM tests in Paper 4.
- **Question cause.** The harness does not log per-fix d², so the cause of the
  accepted outlier is not isolated in this run; per-fix d² tracing is a
  [PENDING] addition.

### P3 (minor revision)

- **MAJOR consequence + device key boundary.** Threats now state the late
  `lost_mode` replay consequence and summarise the `MT_DEVICE_KEY` and
  fingerprint-adoption boundary (`devices.py:140-205`, `config.py`).
- **MINOR** Poll interval wording is standardised and stale comment locations
  are named.
- **Question cross-restart persistence.** §2.3 states the tracker is
  SharedPreferences-backed and survives service restarts.

### P4 (minor revision)

- **MAJOR ADR placeholders + audit guard.** The reproducibility protocol now
  names the 0-byte ADR placeholders and the audit self-exclusion guard.
- **MINOR SHA256SUMS exclusions.** The paper lists what the manifest excludes
  (LaTeX intermediates, `sim/out`, Python bytecode).
- **Question Postgres gate.** The minimum gate before wiring is the 4/4 parity
  test plus a PostgreSQL capacity load test at 500, 1000 and 2000 devices
  [PENDING].

## Anara P0/P1/P2/P4 pass (consolidated R1 items)

Anara's P0/P1/P2/P4 findings were delivered through the bridge notes and are
recorded here. The verbatim `anara-review.md` file holds the P3 block only.
Each item is resolved in the rebuilt PDFs:

- **P0:** capacity row now carries the archived 2026-08-22 date; the baseline
  row carries both `[MEASURED]` and `[SUPERSEDED]`; the repository handle and
  AGPL-3.0-only licence are in both the authorship section and Reproducibility.
- **P1:** Appendix A now uses the 1181 overlapping 20-fix windows per hour with
  a union-bound statement (1181 p^20; 4.4e-8/h at p=0.301, 2.8e-4/h at
  p=0.466); §4.1's worst-case mixed-day bound is recomputed as 13.67 %/day
  (was 14.3) and the location share is stated; 0.76 is marked as %/h at 3 s;
  `I` units are stated; the 3.7 % 95 % upper bound on 0/80 is added.
- **P2:** verified the built PDF has one clean Table 1 (no duplicate, 0
  overfull boxes); the gates are no longer called independent; §7 commands
  are in a verbatim block with `--offline` intact and the seed-sweep command
  added.
- **P3:** refresh audit, SMS two models, raw archive, layout and comment nits
  (see the Anara P3 section above).
- **P4:** `SHA256SUMS.txt` scope is narrowed to research-dossier artefacts;
  repo-side evidence (archived capacity report, Gradle XML, Jest/Pytest
  output) is cited by path at pin `badb11b9` and is not hashed in the manifest.
  The checksum script now also excludes `.github/`.

## Open items (not defects)

- 48 h D1 battery run (needs the physical device).
- Field traces for filter NIS and innovation whiteness.
- Postgres routing and load test.
- Implementation and tests for the two P3 gaps.
- Author confirmation of the affiliation string.
