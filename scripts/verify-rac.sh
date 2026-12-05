#!/usr/bin/env bash
# RAC (runtime assertion checking): compiles the specified classes with openjml --rac and runs
# the drivers in verification/rac/. A contract violated at run time makes the driver fail.
# Exit: 0 all drivers OK, 1 a driver failed, 2 OpenJML/javac not configured.
# Log: docs/verification/logs/rac-*.log
set -uo pipefail
source "$(dirname "$0")/openjml-env.sh"

if ! command -v javac > /dev/null; then
  echo "javac (JDK 21) not found: needed to compile the RAC drivers (R23)."
  exit 2
fi

LOG="$LOG_DIR/rac-$STAMP.log"
OUT="target/rac"
rm -rf "$OUT"
mkdir -p "$OUT"
STATUS=0
: > "$LOG"

run_driver() { # name, expected text, sources...
  local name="$1" expected="$2"
  shift 2
  echo "== RAC $name" | tee -a "$LOG"
  if ! "$OPENJML" --rac -d "$OUT" --source-path src/main/java --specs-path specs "$@" >> "$LOG" 2>&1; then
    echo "   compile FAILED" | tee -a "$LOG"; STATUS=1; return
  fi
  if ! javac --release 21 -cp "$OUT" -d "$OUT" "verification/rac/$name.java" >> "$LOG" 2>&1; then
    echo "   driver compile FAILED" | tee -a "$LOG"; STATUS=1; return
  fi
  local output
  output="$("$OPENJML_RUN" -cp "$OUT" "$name" 2>&1)"
  echo "$output" >> "$LOG"
  if echo "$output" | grep -q "$expected" && ! echo "$output" | grep -qiE "JML.*(violat|assertion)"; then
    echo "   OK: $(echo "$output" | tail -1)"
  else
    echo "$output" | tail -5
    echo "   FAILED" | tee -a "$LOG"; STATUS=1
  fi
}

run_driver RacSmoke "RAC smoke OK" src/main/java/br/ufrn/sigbarbershop/domain/Money.java
run_driver PoolRac "RAC pool OK" \
  src/main/java/br/ufrn/sigbarbershop/repository/jdbc/SimpleConnectionPool.java \
  src/main/java/br/ufrn/sigbarbershop/repository/jdbc/PoolExhaustedException.java

if [ "$STATUS" -eq 0 ]; then echo "RAC OK (log: $LOG)"; else echo "RAC FAILED (see $LOG)"; fi
exit "$STATUS"
