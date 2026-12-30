#!/usr/bin/env bash
set -euo pipefail
REPO_DIR="${1:-$HOME/Projects/magneetar}"
OUT="00-provenance/REPO_SNAP_$(date -u +%Y%m%dT%H%M%SZ).txt"
{
  echo "date_utc=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "repo_dir=$REPO_DIR"
  git -C "$REPO_DIR" rev-parse HEAD
  git -C "$REPO_DIR" status --short
  git -C "$REPO_DIR" log -n 5 --oneline
} > "$OUT"
echo "Wrote $OUT"
