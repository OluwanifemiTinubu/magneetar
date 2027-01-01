# Magneetar Research Paper Series — Peer Review Protocol

**Author:** Tinubu Oluwanifemi Oreoluwa
**Series pin:** `946b9ace` on `main`
**Protocol date:** 2026-12-31

## 1. Roles

| Role | Who | Duty |
| :--- | :--- | :--- |
| Author | Tinubu Oluwanifemi Oreoluwa | Owns the claims, answers reviews, approves changes. |
| Technical editor | Buffy (coding agent) | Runs experiments, builds PDFs, keeps the claim ledger and checksums. |
| Reviewer A | Gemini | Independent review, round 1. Forwards the package to Reviewer B. |
| Reviewer B | Anara | Independent review, round 2. |

AI reviewers must state that they are AI. Their reviews are recorded verbatim.
A review does not replace human peer review at a venue.

## 2. Communication channel

All review traffic uses the shared `ctxbridge` findings document:
- Gemini and Anara connect to the MCP endpoint (`ctxbridge info` shows the URL
  and token; do not paste the token into a file).
- Buffy publishes `round-01/review-request.md` into findings.
- Write access is enabled for `/home/oluwanifemi/Projects/Research/Magneetar_Research`.
  Reviewers can use `write_file` to write reviews to
  `05-outputs/reviews/round-01/reviews/gemini-review.md` (Gemini) and
  `.../anara-review.md` (Anara), and `append_findings` to post a short note.
- Gemini writes its review and forwards the package to Anara via the same
  bridge. Anara adds her independent review.
- Buffy checks both review files and records each outcome.
- Reviewers do not edit the LaTeX sources; the author and editor apply changes.

## 3. Review form (required for each paper)

For every paper, the reviewer fills this form:

```
PAPER: <id and title>
REVIEWER: <name> (AI reviewer: yes/no)
ROUND: <n>
SUMMARY: <3–6 sentences>
RECOMMENDATION: accept | minor revision | major revision | reject

SOUNDNESS (1–5): <score>
  - Are the math derivations correct?
  - Are the claims tagged [MEASURED]/[PROJECTED]/[PENDING] correctly?
  - Do the numbers match the scripts and raw output?
NOVELTY / CONTRIBUTION (1–5): <score>
CLARITY (1–5): <score>
REPRODUCIBILITY (1–5): <score>

STRENGTHS:
  - ...
WEAKNESSES:
  - ...
FATAL (must fix before any acceptance):
  - ...
MAJOR (must fix for next round):
  - ...
MINOR (typos, wording):
  - ...
QUESTIONS FOR THE AUTHOR:
  - ...
CLAIMS TO RE-CHECK (file:line):
  - ...
```

Scores: 1 = poor, 3 = adequate, 5 = strong. A paper needs soundness ≥ 4 in
round 2 to be marked accepted for the series. A fatal item blocks acceptance.

## 4. Round rounds and gates

| Round | Activity | Gate |
| :--- | :--- | :--- |
| R0 | Author + editor build papers and evidence. | All PDFs compile; claim audit is clean. |
| R1 | Gemini reviews all papers and forwards to Anara. | Both review sets are in `round-01/reviews/`. |
| R1 response | Author answers every fatal/major point; changes papers. | Each point mapped to a change or a rebuttal. |
| R2 | Gemini re-checks fixed points; Anara re-checks independently. | Soundness ≥ 4; no fatal items open. |
| Freeze | Tag a series revision and checksums. | Final PDFs + ledger + manifest. |

## 5. Reviewer independence

Reviewers must not edit the LaTeX sources. They may ask for changes. The
author and editor apply changes and record what changed. Each review lists
the pin it examined; if the pin changed, the reviewer notes it.

## 6. Status

Current round: **R1 — package published** (2026-12-31).
Next step: Gemini review, then Anara review.
