#!/usr/bin/env bash
# Code and JML metrics for the delivery package (E7-3, issue #42).
# Writes docs/entrega/05-metricas.md and prints it. The number of proved methods comes from the
# most recent ESC log (docs/verification/logs/esc-*.log); pass --esc to run scripts/verify-esc.sh
# first (needs OPENJML_HOME). Only the JDK is required otherwise.
# Exit: 0 OK, 1 the metrics program failed, 2 java not found / ESC could not run.
set -uo pipefail
cd "$(dirname "$0")/.."

if ! command -v java > /dev/null; then
  echo "java (JDK 17+) not found"
  exit 2
fi

if [ "${1:-}" = "--esc" ]; then
  bash scripts/verify-esc.sh || { echo "ESC did not pass; metrics not generated"; exit 2; }
fi

LOG="$(ls -t docs/verification/logs/esc-*.log 2> /dev/null | head -1)"
OUT="docs/entrega/05-metricas.md"
mkdir -p docs/entrega

if ! java scripts/Metrics.java ${LOG:+"$LOG"} > "$OUT.tmp" 2> /dev/null; then
  java scripts/Metrics.java ${LOG:+"$LOG"} > /dev/null   # shows the error
  rm -f "$OUT.tmp"
  exit 1
fi
mv "$OUT.tmp" "$OUT"
cat "$OUT"
echo
echo "-> $OUT"
