#!/usr/bin/env bash
# Controlled mutation for the live demo (docs/entrega/04-estrategia-verificacao.md, step 4).
# Copies the sources to a temporary folder, removes the "insufficient balance" check from
# PointsLedger.redeem and runs the ESC on the mutated class. The prover must reject it: without
# the check, "balance = balance - cost" can make the balance negative (invariant 0 <= balance)
# and the exceptional case promised by the contract no longer happens.
# The repository itself is never modified.
# Exit: 0 the mutation was caught (expected), 1 the mutation was NOT caught, 2 setup problem.
# Log: docs/verification/logs/mutation-*.log
set -uo pipefail
source "$(dirname "$0")/openjml-env.sh"

TARGET="br/ufrn/sigbarbershop/domain/PointsLedger.java"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
cp -r src/main/java "$WORK/src"

# The original check, three lines:  if (cost > balance) { throw ...; }
if ! grep -q "if (cost > balance) {" "$WORK/src/$TARGET"; then
  echo "mutation point not found in $TARGET"
  exit 2
fi
# Portable in-place edit (GNU and BSD/macOS sed differ on -i).
sed '/if (cost > balance) {/,/^        }/d' "$WORK/src/$TARGET" > "$WORK/mutated.java" \
  && mv "$WORK/mutated.java" "$WORK/src/$TARGET"

echo "== mutation: PointsLedger.redeem without the 'cost > balance' check"
diff -u "src/main/java/$TARGET" "$WORK/src/$TARGET" | sed -n '/^@@/,$p'

LOG="$LOG_DIR/mutation-$STAMP.log"
echo "== openjml --esc on the mutated PointsLedger -> $LOG"
"$OPENJML" --esc --progress --source-path "$WORK/src" --specs-path specs "$WORK/src/$TARGET" > "$LOG" 2>&1
grep -E "^ *(Valid|Invalid|Timeout|Error|Skipped):" "$LOG"
echo "-- failed proof obligations:"
grep -E "verify: The prover cannot establish" "$LOG" \
  | sed -E 's#^.*/([A-Za-z]+\.java:[0-9]+): verify: The prover cannot establish an assertion \(([A-Za-z]+):.* in method ([A-Za-z]+).*#   \1  \2 (method \3)#' \
  | sort -u

if log_status "$LOG"; then
  echo "MUTATION NOT CAUGHT (unexpected)"
  exit 1
fi
echo "MUTATION CAUGHT: the ESC rejects the mutated code (expected)"
exit 0
