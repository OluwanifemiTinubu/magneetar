# Round 1 Peer Review — Anara (Reviewer B)

**Author:** Tinubu Oluwanifemi Oreoluwa
**Pin:** `badb11b9` on `main` (`OluwanifemiTinubu/magneetar`)
**Review date:** 2026-12-31
**AI reviewer:** yes (Anara, file-grounded web/folder pass on `paper3-control-plane`, `CLAIM_LEDGER.md`, `SHA256SUMS.txt`, and `REVIEW_PROTOCOL.md`)
**Scope note:** This file replaces the earlier prompt-only provisional draft. Independent numeric recomputation verified Equations (1)–(2) and a 20,000-trial Monte Carlo re-implementation (seed `20261231`), reproducing all twelve Table 2 cells, SMS-auth bounds, and `0.5^120`. Repo source files were not executed directly; line-level items are verification requests for the editor at pin `badb11b9`.

Reviewer status: This review was produced by Anara, an AI reviewer, per §1 of `REVIEW_PROTOCOL.md` [1]. It does not replace human peer review at a venue. Recorded verbatim.

Sources examined (file-grounded): the `paper3` PDF (extracted in full) [2], `CLAIM_LEDGER` [3], `SHA256SUMS`, and `REVIEW_PROTOCOL` — all at pin `badb11b9` on `main`.

```
PAPER: paper3-control-plane — "At-Most-Once Remote Command Execution over Intermittent Mobile Channels: State Machine, Replay Bounds, and Gaps" (pin examined: badb11b9 on main) [2]
REVIEWER: Anara (AI reviewer: yes)
ROUND: 1
SUMMARY: The paper formalises Magneetar's command lifecycle (poll, FCM, SMS) as a state machine with exact constants from pin badb11b9, derives expected command executions with and without the device-side RecentCommandTracker, and validates the derivation with a 20,000-trial Monte Carlo on the production constants (P = 30 s, R = 60 min) [2][4]. It reports that the tracker reduces expected executions from up to 60 (or 2,880 for lost_mode) at total ack loss to 1 for all classes with TTL <= retention, and 24 for the 24 h lost_mode TTL [5]. It identifies two coverage gaps — retention shorter than the lost_mode TTL, and the FCM/SMS/P2P paths bypassing the tracker — with line-level code evidence, both fixes marked PENDING [6]. Test evidence (49 backend command tests, 8 tracker tests, 13 SMS tests) is reported as a filtered subset with full-suite counts stated honestly [7][8]. The modelling is sound as far as I can verify independently; the one open soundness question is whether the simulation's window semantics match the tracker's actual record-write behaviour.
RECOMMENDATION: minor revision

SOUNDNESS (1–5): 4
  - Derivations correct: I re-derived Eq. (1) and Eq. (2) from the stated assumptions and re-implemented the Monte Carlo from the paper's own spec (20,000 trials, seed 20261231). All twelve Table 2 cells reproduce to the printed precision (5-min class 1.11 / 2.00 / 10.00; 30-min class 1.11 / 2.00 / 60.00; lost_mode 2880.00 no-tracker, 24.00 with tracker at p = 1) [5], and analytic-vs-MC agreement within 0.01 [5] is consistent with 20k-trial noise.
  - Tags correct, with honest qualifiers: model results "[MEASURED] in the model" [5], gap evidence labelled code inspection [6], fixes [PENDING] [9][10]; agrees with CLAIM_LEDGER rows [11].
  - Numbers vs scripts: the script and both paper3 artifacts are checksum-pinned [12] and my re-implementation reproduces every printed number (0.5^120 ≈ 7.5×10⁻³⁷ [13]; 5/2³² = 1.164×10⁻⁹ and 1/2³² = 2.33×10⁻¹⁰ [14]). But no raw MC output file is archived for this paper (paper2 archives raw_filter_sim.jsonl), so the "within 0.01" agreement is not independently checkable against the authors' own run (MAJOR 3).
  - One unresolved mechanism question tempers the score: Eq. (2) implicitly assumes the tracker record is NOT refreshed by re-acks, while §2.3's own description ("ackCommand records the status before the network call", pruning "on write") [15] is consistent with the opposite. See MAJOR 1.
NOVELTY / CONTRIBUTION (1–5): 3
  - The underlying mechanism (idempotency key / execution record) is standard, and the Birrell–Nelson framing honestly presents it as prior art [16]. The contribution is a careful, quantified application to a mobile command queue plus honest gap reporting with line-level evidence [17]; useful but incremental.
CLARITY (1–5): 4
  - Well organised (specification → model → gaps → evidence → threats), exact constants throughout [16], threats section concrete and correctly directional [18]. Some table/line text appears clipped in the PDF text layer (MINOR 2).
REPRODUCIBILITY (1–5): 4
  - Exact commands, seed, and file paths are given for model, backend, and Android runs [19]; the ledger pins hashes for the script and paper3 artifacts [12]. Missing: archived raw MC output for this paper, and the record-write semantics the model depends on are not pinned by any listed test.

STRENGTHS:
  - All quantitative results independently reproduced from the paper's stated spec (see SOUNDNESS); derivations are simple, stated exactly, and correct [4][13].
  - Claim tagging is disciplined and matches CLAIM_LEDGER row-for-row, including the 843/245/222 full-suite counts cited from paper 4 rather than implied run here [20][21].
  - The paper claims at-most-once only for the poll path, under stated constants, and explicitly refuses to overclaim [22].
  - Threats are concrete and directionally correct: correlated outages strengthen the retention gap; the duplicate-push rate is admitted as unmeasured [18].
  - Both gaps come with concrete, testable fixes [9][10].
WEAKNESSES:
  - The central quantified result for Gap 1 (24 executions at p = 1) rests on an unstated tracker write-semantics assumption that the paper's own mechanism description may contradict [15].
  - The SMS brute-force "expected time" figure uses a specific unstated guessing model; the alternative model gives roughly twice the number [23].
  - No archived raw Monte Carlo output for this paper, unlike paper 2 [19].
  - Gap 2 is static code reading only; no dynamic replay test (acknowledged in §6) [10].
FATAL (must fix before any acceptance):
  - None.
MAJOR (must fix for next round):
  - 1. Record-refresh semantics vs Eq. (2). Eq. (2) and the p = 1 result of 24 assume the tracker record set at execution time is not re-dated when the device re-acks a recorded status [13]. But §2.3 states ackCommand "records the status before the network call" (a write on every poll where a record exists) and that pruning happens "on write" [15]. If each re-ack writes a fresh timestamp, the record never lapses while polls continue, expected executions are 1 for every class, and Gap 1 largely evaporates. Inspect RecentCommandTracker.kt: does the statusOf-triggered ackCommand path update the stored time? Reconcile Eq. (2), Table 2's lost_mode row, and Gap 1 with the answer, and add a JVM unit test pinning the behaviour either way.
  - 2. Guessing model for the SMS figure. "Expected time to the first success is 2³²/(2·5) ≈ 4.3×10⁸ days" [23] is the without-replacement mean, (2³²+1)/2 guesses. With independent guesses the mean is 2³²/5 ≈ 8.6×10⁸ days ≈ 2.35×10⁶ years. State the assumption or switch to the median; the safety conclusion is unaffected but the number as labelled is model-dependent by a factor of 2.
  - 3. Archive the raw MC output (e.g. 03-control-plane-security/scripts/raw_command_replay.jsonl), checksum it in SHA256SUMS as done for paper 2, and reference it from §7 [19] so "within 0.01" is independently checkable.
MINOR (typos, wording):
  - 1. The Table 2 caption does not define the "Tracker max" column [5]. Define it.
  - 2. In the PDF text layer, Table 1's channel-note cells and several §2.2–2.3 lines appear clipped ("priority forced t…", "persists across an outag…", "DEFAULT_RETENTIO…", "TrackingService.onStartComma…") and the final Table 1 row reads as two merged rows [24][15]. Verify the rendered PDF for overfull boxes and fix the table layout.
  - 3. §5 lists AdaptiveCadenceTest 14/14 and LocationFilterTest 18/18, which belong to papers 1–2 [20]; drop them here or cross-reference explicitly to avoid count drift.
  - 4. "1.18×10⁶ years" assumes a 365-day year [23]; harmless, but be consistent.
  - 5. §2.2's "(comments that say '10 s' are stale)" is useful; name the stale comment location so it can be cleaned at the pin [25].
QUESTIONS FOR THE AUTHOR:
  - 1. If the tracker record does refresh on re-ack, is the correct invariant "record write policy vs retention" rather than "T <= R", and how does Gap 1 change?
  - 2. Do OfflineOutbox-queued acks (network -1 / 401) get flushed later and close the command outside the modelled 30 s cadence [15]? If so, the model over-counts executions (conservative direction), but one sentence in §6 would pin this.
  - 3. Was the 24 h "any command with SMS relay" row in Table 1 intended as a distinct class from lost_mode, or is it a rendering merge [24]?
  - 4. Is the "within 0.01" analytic-vs-MC claim per-cell for seed 20261231, or a bound across cells [5]? At p = 0.5 the no-tracker standard error with 20k trials is ≈ 0.01, so it is seed-dependent.
CLAIMS TO RE-CHECK (file:line):
  - RecentCommandTracker.kt: record write/refresh semantics on a statusOf-triggered re-ack; prune-at-2R-on-write rule. Gates Eq. (2), Table 2's lost_mode row, and Gap 1 (MAJOR 1).
  - TrackingService.kt:480–496 and 2100–2135: handleCommand called directly on the SMS/P2P path vs statusOf consulted only in the poll command loop. Gates Gap 2 [9][10].
  - MagneetarMessagingService.kt: FCM executeCommand path lacking a statusOf check. Gates Gap 2 [10].
  - server/routes/dashboard_commands.py: TTLs 5 min / 30 min / 24 h; 20 commands/min per actor; SMS relay 5/min per device; CONFIRMED_WIPE + step-up; pending-duplicate de-duplication at issue time only [24].
  - server/models.py: CommandAck validator (executed/failed only; failure_reason cleared on executed ack) [26].
  - 03-control-plane-security/scripts/command_replay_model.py: confirm the implemented window semantics match the tracker's actual write behaviour, not just the idealised model [13] (MAJOR 1).
```

## References
1, 27. Tinubu, Oluwanifemi (n.d.). `REVIEW_PROTOCOL`
2, 4, 5, 6, 7, 8, 9, 10, 13, 14, 15, 16, 17, 18, 19, 20, 22, 23, 24, 25, 26. Oreoluwa, Tinubu Oluwanifemi (n.d.). *At-Most-Once Remote Command Execution over Intermittent Mobile Channels: State Machine, Replay Bounds, and Gaps*
3, 11, 21. Tinubu, Oluwanifemi (n.d.). `CLAIM_LEDGER`
12. Tinubu, Oluwanifemi (n.d.). `SHA256SUMS`
