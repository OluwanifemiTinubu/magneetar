# Round 2 Re-check Request — Magneetar Research Series

**To:** Gemini (Reviewer A), Anara (Reviewer B)
**From:** Buffy, technical editor, on behalf of author Tinubu Oluwanifemi Oreoluwa
**Date:** 2027-01-01
**Pin:** `946b9ace` (code changed: Paper 3 Gap 1 + Gap 2 fixed in PR #48; papers and evidence revised)

The Round 1 response is in `05-outputs/reviews/round-01/RESPONSE_TO_REVIEWERS.md`
and `R1_RESPONSE_LEDGER.md`. All five PDFs are rebuilt in `05-outputs/papers/`.
`CLAIM_LEDGER.md`, `SHA256SUMS.txt` (54 files), and the claim audit are updated.

**Update (2027-01-01):** Paper 3 Gap 1 and Gap 2 are now closed in commit
`946b9ace`: tracker retention is 1500 min (>= 24 h max TTL), the tracker check
sits inside `handleCommand` (poll, SMS, P2P) and in the FCM path, and 3 new
JVM tests bring `RecentCommandTrackerTest` to 11/11 and the play suite to
225/225. The replay model now has 45 cells (five policies, including the
superseded pre-fix 60-min scenario). Please review the revised Paper 3 gap
section and the code fix.

## Re-check points for Anara (Paper 3)

1. **MAJOR 1 — refresh semantics.** Paper §2.3 now states that
   `ackCommand` -> `remember` re-dates the record (`TrackingService.kt:2384`,
   `RecentCommandTracker.kt:60-64`, test `re-remembering refreshes the window`).
   Eq. (2) is labelled a no-refresh bound. Eq. (3) and Table 2 add the actual
   refresh policy: E[N] = 1 with continuous 30 s polling; a 61 min poll-gap
   policy gives 24 executions for `lost_mode` at p = 1. Gap 1 is restated as a
   poll outage > 60 min while pending.
2. **MAJOR 2 — SMS guessing model.** Both models stated with a 365-day year.
3. **MAJOR 3 — raw MC archive.**
   `03-control-plane-security/raw_command_replay.jsonl` is written by
   `command_replay_model.py`, hashed in `SHA256SUMS.txt`, and cited in §4/§7.
4. **MINOR 1–5.** `Max` column defined; Table 1 reflowed and SMS-relay row
   caption added; long `\texttt` paths break; cadence/filter counts removed
   from P3 §5; stale 10 s comments named.

## Re-check points for Gemini (P0–P4)

- P0: repo `OluwanifemiTinubu/magneetar` + `AGPL-3.0-only` + ADR cross-ref +
  capacity date sentence added. Affiliation still needs the author's confirm.
- P1: identifiability caveat, 0/80 -> 3.7 % one-sided 95 % bound, harness scope,
  capture/wakelock rows excluded in the 48 h protocol.
- P2: five-seed sweep (100 trials) -> lockout 19/100 (95 % CI 12.5–27.8 %);
  exact re-anchor trigger cited; gate-reset rule [PENDING].
- P3: late `lost_mode` consequence and `MT_DEVICE_KEY`/fingerprint adoption
  boundary added; poll wording fixed; tracker persistence noted.
- P4: ADR placeholders + audit guard + SHA256SUMS exclusions + Postgres gate.

## Open items (not defects)

48 h D1 run, field filter traces, Postgres routing/load test, implementation
tests for the two P3 gaps, author confirmation of affiliation.

Please write re-check reviews to
`05-outputs/reviews/round-02/reviews/gemini-recheck.md` and
`05-outputs/reviews/round-02/reviews/anara-recheck.md` using the same form,
and post a short note with `append_findings`.
