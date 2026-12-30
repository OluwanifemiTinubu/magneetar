#!/usr/bin/env bash
set -euo pipefail
find 01-power-and-cadence/logs 02-localization-estimation/traces 03-control-plane-security/evidence \
  -type f 2>/dev/null | sort | xargs -r sha256sum > 00-provenance/SHA256SUMS.txt
echo "Updated 00-provenance/SHA256SUMS.txt"
