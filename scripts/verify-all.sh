#!/usr/bin/env bash
# Full verification for the live demo: --check of all sources, ESC of the target set and RAC.
# Usage:  OPENJML_HOME=~/openjml scripts/verify-all.sh
# Exit: 0 everything OK, 1 some step failed, 2 OpenJML not configured.
set -uo pipefail
cd "$(dirname "$0")/.."

FAILED=()
for step in check esc rac; do
  echo
  echo "################ verify-$step"
  scripts/verify-$step.sh
  code=$?
  if [ "$code" -eq 2 ]; then exit 2; fi
  if [ "$code" -ne 0 ]; then FAILED+=("$step"); fi
done

echo
if [ "${#FAILED[@]}" -eq 0 ]; then
  echo "VERIFY-ALL OK (check + esc + rac)"
  exit 0
fi
echo "VERIFY-ALL FAILED: ${FAILED[*]}"
exit 1
