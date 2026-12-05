#!/usr/bin/env bash
# Type-checks the JML of ALL production sources (openjml --check): contracts of services,
# repositories and HTTP must at least be well-formed, even where the ESC does not run.
# Exit: 0 ok, 1 JML errors, 2 OpenJML not configured. Log: docs/verification/logs/check-*.log
set -uo pipefail
source "$(dirname "$0")/openjml-env.sh"

LOG="$LOG_DIR/check-$STAMP.log"
mapfile -t SOURCES < <(find src/main/java -name '*.java' | sort)
echo "== openjml --check (${#SOURCES[@]} files) -> $LOG"
"$OPENJML" --check --source-path src/main/java --specs-path specs "${SOURCES[@]}" > "$LOG" 2>&1
if log_status "$LOG"; then
  echo "CHECK OK ($(grep -c 'warning:' "$LOG") warnings)"
  exit 0
fi
grep -E ": error:" "$LOG" | head -20
echo "CHECK FAILED (see $LOG)"
exit 1
