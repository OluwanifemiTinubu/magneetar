#!/usr/bin/env bash
set -euo pipefail
echo "=== Drift / Tag Check ==="
grep -rnE "Sentinel|Waari|magneetar\.com|magneetar\.me|BSL|AGPL|21\.6%|573|653|817|241" \
  --exclude-dir=.git --exclude-dir=logs --exclude-dir=traces . || true
echo "=== Unpinned [PENDING] / [PROJECTED] items ==="
grep -rnE "\[PENDING\]|\[PROJECTED\]|\[DRIFT\]" \
  --exclude-dir=.git --exclude-dir=logs --exclude-dir=traces . || true
