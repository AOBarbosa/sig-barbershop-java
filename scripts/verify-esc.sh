#!/usr/bin/env bash
# ESC (static verification) of the target set in verification/targets.txt.
# Exit: 0 every method valid (skipesc ones excluded), 1 failures, 2 OpenJML not configured.
# Log: docs/verification/logs/esc-*.log
set -uo pipefail
source "$(dirname "$0")/openjml-env.sh"

read_targets
LOG="$LOG_DIR/esc-$STAMP.log"
echo "== openjml --esc (${#TARGETS[@]} files) -> $LOG"
"$OPENJML" --esc --progress --source-path src/main/java --specs-path specs "${TARGETS[@]}" > "$LOG" 2>&1
grep -E "^ *(Valid|Invalid|Timeout|Error|Skipped):|TOTAL METHODS|DURATION" "$LOG"
if log_status "$LOG"; then
  echo "ESC OK"
  exit 0
fi
echo "-- methods with problems:"
grep -E "Completed proof .*(with warnings|ERROR|timeout)" "$LOG" \
  | sed -E 's/.*proof of br\.ufrn\.sigbarbershop\.//; s/ with prover.* - / => /; s/ \[.*//' | sort -u
grep -E ": error:" "$LOG" | head -10
echo "ESC FAILED (see $LOG)"
exit 1
