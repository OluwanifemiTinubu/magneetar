# IEEE TDSC submission package for Paper 3 (P3 control plane)

Status: draft for author review. Source: Paper 3 at research pin `946b9ace`
(paper: `05-outputs/papers/paper3-control-plane.tex`).
Dossier prose keeps the pin. The IEEE manuscript moves the pin to the
reproducibility statement.

## 1. Journal-ready abstract (IEEE style)

Target: one paragraph, self-contained, no citations, no equations, no table
references. Word count: 225.

> Abstract—Remote lock, alarm, and data-wipe commands must execute at most
> once, even when acknowledgements are lost or a mobile device is offline.
> This paper formalises the command control plane of Magneetar, an open-source
> anti-theft system that delivers commands over a 30 s poll, push messaging,
> and SMS. The server re-delivers each command while it is pending. A
> persistent device tracker records the outcome, so a lost acknowledgement
> causes a repeated acknowledgement instead of a repeated execution. We derive
> the expected number of executions with and without the tracker, verify the
> result with 20,000-trial Monte Carlo runs on production constants, and show
> a refresh effect: the tracker re-dates its record on each acknowledgement
> attempt, so at-most-once execution holds for any outage a command can
> survive, provided the retention window is at least the longest command
> lifetime. An audit of an earlier release found two violations of this
> condition. A 60 min retention window was shorter than the 24 h lifetime of
> lost-mode commands, which allowed up to 24 executions after a 61 min poll
> gap. Push, SMS, and peer-to-peer paths also bypassed the tracker. We report
> both gaps, close them with one guard on every command path, and give the
> tests and model that pin the corrected bound. We also bound SMS command
> guessing under two attacker models and state a falsification condition for
> each claim.

Index Terms—At-most-once delivery, idempotency, remote command execution,
mobile security, intermittent connectivity, replay attacks, dependability,
Android.

Notes:
- "Magneetar" stays in the abstract as the system name. TDSC accepts a named
  system when the contribution is the mechanism, not the app.
- Do not add the repository URL or commit hash here. Put them in Section VII
  (Reproducibility and Artifact Availability), per IEEE style.
- Confirm the target's abstract limit on the submission page (TDSC is normally
  250 words). If the limit is 200 words, cut the two sentences that explain
  the 60 min/24 h numbers to one sentence.

## 2. Locked claims (proven in text)

Claim 1 (refresh invariant).
Statement: With the refresh policy, consecutive poll gaps of at most the
retention R imply one execution per command. When R is at least the longest
command lifetime, every outage a command can survive is shorter than R, so no
replay is possible on the poll path.
Evidence: `TrackingService.kt:2384` calls `remember` before the ack;
`RecentCommandTrackerTest` cases "re-remembering refreshes the window",
"retention covers the 24 hour maximum server TTL", and "re-ack refresh keeps
a command known past 24 hours"; replay model cells for the 30 s poll and the
1501 min gap.
Falsifier: a poll gap shorter than R after which a still-pending command
executes again, or an acknowledgement path that does not call `remember`.

Claim 2 (pre-fix replay bound).
Statement: At the earlier pin, R = 60 min was shorter than the 1440 min
`lost_mode` lifetime. A 61 min poll gap gave up to 24 `lost_mode` executions
at full ack loss. Without a tracker, expected executions at full ack loss
were 10 for 5 min commands, 60 for 30 min commands, and 2880 for 24 h
commands.
Evidence: replay model policy `tracker_refresh_prefix_gap` and the
`raw_command_replay.jsonl` table (45 cells, 5 policies, seed 20261231);
analytic and Monte Carlo agree within 0.01 per cell.
Falsifier: run the model with R = 60 min, gap 61 min, T = 1440 min, p = 1.
If the result is not 24, the claim is refuted.

Claim 3 (cross-channel bypass).
Statement: At the earlier pin, only the poll loop consulted the tracker.
Push, SMS, and peer-to-peer paths could execute a command id that the tracker
already held. The fix moves one tracker check to the top of `handleCommand`
(poll, SMS, P2P) and adds the same check to the FCM path, which records the
outcome before its ack.
Evidence: `TrackingService.kt:2155-2168`,
`MagneetarMessagingService.kt:191-204` and `308-311`,
`P2pOfflineService.kt:314`; tracker unit tests pass (11/11).
Falsifier: a duplicate FCM message with one command id that executes twice
on a device at the fixed pin. This experiment is not yet run.
Status: code-verified, device test pending. State this limit in the paper.

Claim 4 (SMS guessing bounds).
Statement: The SMS pairing code is 32 bits. With at most 5 attempts per day,
the daily success probability is at most 5/2^32 = 1.16e-9. Under guesses
without replacement the mean time to first success is about 1.18 million
years; under independent guesses it is about 2.35 million years. The safety
conclusion does not depend on the guessing model.
Evidence: `SmsCommandReceiver.kt` code inspection; `SmsCommandTest` 13/13;
arithmetic in Paper 3 Section 2.4.
Falsifier: a receiver path that accepts more than 5 attempts per day, or a
code with less than 32 bits of entropy.

## 3. Section blueprint for the TDSC manuscript

Map the current Paper 3 sections to the TDSC structure. Keep the same
evidence; change the framing.

1. Introduction
   - Lead with the semantic paradox: a fixed-TTL replay window is not enough
     when the ack path itself refreshes the record.
   - State the four contributions and the falsifiers in one paragraph.
2. Threat model and assumptions
   - Intermittent connectivity, lost acks, duplicate push, SMS relay,
     attacker who can guess codes but is rate-limited.
   - Out of scope: rooted device, stolen device key, server compromise.
3. System and state-machine model
   - Command states, TTL table, three channels, tracker record.
   - Current Section 2, compressed; keep the exact constants table.
4. Replay and refresh semantics
   - Eq. (1)-(3), the refresh policy, the invariant, the Monte Carlo table,
     and the pre-fix scenario. Current Section 3.
5. Cross-channel bypass and remediation
   - Gap 1 and Gap 2, the fixes, the tests. Current Section 4.
   - Frame as a structural blind spot in the control plane, not as bug fixes.
6. Channel and guessing bounds
   - The two SMS models side by side, with the boundary conditions.
     Current Section 2.4, moved here and expanded.
7. Threats to validity, open experiments, and reproducibility
   - Duplicate-push device experiment and end-to-end replay test as pending
     work. Artifact availability with repo, tag, license. No hashes in the
     prose.
8. Conclusion

## 4. Items to close before submission

- Run the duplicate-push and end-to-end device replay test (Claim 3
  falsifier). Without it, Claim 3 stays code-verified only.
- Convert the manuscript to the IEEEtran two-column template.
- Decide the author list, ORCID, and affiliation block.
- Write the AI-use disclosure for the target journal's policy.
- Check whether TDSC asks for a double-blind initial upload.
- Add the artifact statement with license (AGPL-3.0-only for code,
  CC-BY-4.0 for the manuscript) and a DOI-bearing archive if available.
