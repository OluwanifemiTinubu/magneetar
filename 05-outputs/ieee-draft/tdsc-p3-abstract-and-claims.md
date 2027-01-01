# IEEE TDSC submission package for Paper 3 (P3 control plane)

Revision note (2027-01-01): `tdsc-p3.tex` now has a threat and fault model,
an expanded reference list (10 entries), audit pins and line numbers moved to
Appendix A, corrected retention notation, and an open-verification table.

Status: draft for author review. Source: Paper 3 at research pin `946b9ace`
(paper: `05-outputs/papers/paper3-control-plane.tex`).
Dossier prose keeps the pin. The IEEE manuscript moves the pin to the
reproducibility statement.

## 0. Target rules checked on the web (2027-01-01)

Sources:
- Computer Society author guidelines:
  https://www.computer.org/publications/author-resources
- TDSC author information:
  https://www.computer.org/csdl/journal/tq/write-for-us/15068
- TDSC submission site:
  https://ieee.atyponrex.com/journal/tdsc-cs

Confirmed rules:
- Manuscript files: Word, plain text, or LaTeX. Journals require the IEEE
  article template. All files are converted to PDF on submission. Markdown
  is not listed, so do not upload the `.md` file.
- Abstract: one paragraph, no equations or references. Computer Society
  journals limit a regular paper abstract to 100-200 words. TDSC is a
  Computer Society journal, so the IEEE Author Center 250-word figure does
  not apply. The abstract above is 200 words.
- Papers: regular paper 12 double-column pages, including references and
  biographies. A submission may be up to 18 pages, with a Mandatory
  Overlength Page Charge of $220 per page over 12 after final layout.
  Short paper 8 pages, comments 2 pages.
- Review: single-anonymous. Submit named files. No double-blind upload.
- Portal: IEEE Author Portal (`ieee.atyponrex.com/journal/tdsc-cs`).
  Author limit: two submissions per calendar month, as coauthor included.
  More than nine authors needs a justification and editor approval.
- No new co-authors during revision. A rejected paper normally needs a
  six-month wait before resubmission.
- Supplemental material: separate files, no page limit, not inside the main
  PDF. Final accepted materials need one editable copy (.doc or .tex) that
  matches the accepted PDF.

## 1. Journal-ready abstract (IEEE style)

Target: one paragraph, self-contained, no citations, no equations, no table
references. Word count: 200 (Computer Society limit for a regular paper: 100-200).

> Remote lock, alarm, and data-wipe commands must execute at most once, even when acknowledgments are lost or the device is offline. This paper formalizes the command control plane of Magneetar, an open-source anti-theft system that delivers commands over a 30 s poll, push messaging, and SMS. The server re-delivers each command while it is pending. A persistent device tracker records the outcome, so a lost acknowledgment causes a repeated acknowledgment instead of a repeated execution. We derive the expected number of executions with and without the tracker and verify it with 20,000-trial Monte Carlo runs on production constants. Because the tracker re-dates its record on each acknowledgment attempt, at-most-once execution holds for any outage a command can survive, provided the retention window covers the longest command lifetime and the device store remains intact. An audit found two violations: a 60 min retention window was shorter than the 24 h lifetime of lost-mode commands, allowing up to 24 executions after a 61 min poll gap, and push, SMS, and peer-to-peer paths bypassed the tracker. We report the gaps, close them with one guard on all command paths, bound SMS guessing under two attacker models, and state a falsifier for each claim.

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
replay is possible on the poll path while the tracker store persists.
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
