#!/usr/bin/env bash
set -euo pipefail
# AGPL-3.0-only is the current licence (LICENSE.md), so it is not a drift term.
echo "=== Drift / Tag Check ==="
grep -rnE "Sentinel|Waari|magneetar\.com|magneetar\.me|BSL|21\.6%|573|653 tests|817|241" \
  --exclude-dir=.git --exclude-dir=logs --exclude-dir=traces --exclude-dir=05-outputs \
  --exclude='CLAIM_AUDIT_*.txt' --exclude='REPO_SNAP_*.txt' --exclude='SHA256SUMS.txt' \
  --exclude='*.jsonl' \
  --exclude='*.pdf' --exclude='*.aux' --exclude='*.bbl' --exclude='*.blg' \
  --exclude='*.log' --exclude='*.out' --exclude='*.fls' --exclude='*.fdb_latexmk' \
  --exclude='audit_claims.sh' --exclude='test-count-evidence.md' . \
  | grep -vE '\[SUPERSEDED\]|\[RESOLVED\]' || true
echo "=== Unpinned [PENDING] / [PROJECTED] items ==="
grep -rnE "\[PENDING\]|\[PROJECTED\]|\[DRIFT\]" \
  --exclude-dir=.git --exclude-dir=logs --exclude-dir=traces --exclude-dir=05-outputs \
  --exclude='CLAIM_AUDIT_*.txt' --exclude='REPO_SNAP_*.txt' --exclude='*.jsonl' \
  --exclude='*.pdf' . || true
