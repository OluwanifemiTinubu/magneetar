#!/usr/bin/env bash
# Hash every research artefact except generated LaTeX intermediates, bytecode,
# and the manifest itself. Writes 00-provenance/SHA256SUMS.txt.
set -euo pipefail
find . -type f \
  -not -path './.git/*' \
  -not -path './.github/*' \
  -not -path '*/__pycache__/*' \
  -not -path '*/sim/out/*' \
  -not -name 'SHA256SUMS.txt' \
  -not -name '*.aux' -not -name '*.bbl' -not -name '*.blg' \
  -not -name '*.log' -not -name '*.out' \
  | sort | xargs -r sha256sum > 00-provenance/SHA256SUMS.txt
echo "Updated 00-provenance/SHA256SUMS.txt ($(wc -l < 00-provenance/SHA256SUMS.txt) files)"
