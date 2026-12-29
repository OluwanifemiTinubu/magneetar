# Architecture Decision Records (ADR)

## What is an ADR?

An Architecture Decision Record (ADR) captures an important technical decision made during the development of Magneetar.

Each ADR explains:

- The problem or context
- The decision that was made
- Alternative approaches that were considered
- The consequences of the decision

## Naming Convention

Each ADR is stored as a separate Markdown file named `NNNN-short-title.md`.

The top heading uses the form `# ADR-NNNN: Title`.

Files live in this folder.

## Index

| Original ID | Canonical ID | Title | Status |
| --- | --- | --- | --- |
| 0000 | 0000 | Use Architecture Decision Records | Accepted |
| 0001 | 0001 | Documentation-Driven Development | Accepted |
| 0001 | 0007 | SQLite as Primary Database | Superseded |
| 0002 | 0002 | Backend Single Source of Truth | Accepted |
| 0002 | 0008 | Device Key Authentication Architecture | Accepted |
| 0003 | 0003 | API First Architecture | Accepted |
| 0004 | 0004 | Event Driven Notifications | Accepted |
| 0005 | 0005 | Postgres Storage Interface | Amended |
| 0006 | 0006 | Play Submission Gated on Real-World Validation | Accepted |
| 0009 | 0009 | Policy-Compliant Foreground Tracking & Armed Capture | Accepted |

## Why the numbers collided

Two records shared an original number:

- 0001: "Documentation-Driven Development" and "SQLite as Primary Database".
- 0002: "Backend Single Source of Truth" and "Device Key Authentication Architecture".

The SQLite record was superseded by ADR-0005 (PostgreSQL storage interface).

The device key record was moved to its own canonical number (0008).

## The bigger pattern: anti-fragile systems thinking

The SQLite → Postgres pivot (ADR-0001 superseded by ADR-0005) and the gating of the store release on real-world validation (ADR-0006) are proof of anti-fragile systems thinking.

Early bets were written down.

Field constraints falsified or constrained them.

The gate is encoded in the architecture instead of shipping a brittle demo.
