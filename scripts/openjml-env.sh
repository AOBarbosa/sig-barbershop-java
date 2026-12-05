#!/usr/bin/env bash
# Shared setup for the verify-*.sh scripts (sourced, not executed).
# Requires OPENJML_HOME pointing to the folder that contains the 'openjml' executable.
# Sets: OPENJML, OPENJML_RUN, LOG_DIR, STAMP; moves to the repository root.

cd "$(dirname "${BASH_SOURCE[0]}")/.."

if [ -z "${OPENJML_HOME:-}" ]; then
  echo "OPENJML_HOME is not set. Install OpenJML 21.0.29 (macOS/Linux; Windows only via WSL)"
  echo "and export OPENJML_HOME pointing to its folder. See README.md."
  exit 2
fi
OPENJML="$OPENJML_HOME/openjml"
OPENJML_RUN="$OPENJML_HOME/openjml-run"
if [ ! -x "$OPENJML" ]; then
  echo "openjml executable not found in $OPENJML_HOME"
  exit 2
fi

LOG_DIR="docs/verification/logs"
mkdir -p "$LOG_DIR"
STAMP="$(date +%Y%m%d-%H%M%S)"

# Files listed in verification/targets.txt (globs allowed), one per array element.
read_targets() {
  local line
  TARGETS=()
  while IFS= read -r line || [ -n "$line" ]; do
    line="${line%%#*}"
    line="$(echo "$line" | tr -d '[:space:]')"
    [ -z "$line" ] && continue
    # shellcheck disable=SC2206
    local expanded=( $line )
    TARGETS+=( "${expanded[@]}" )
  done < verification/targets.txt
}

# Exit status of an ESC/check log: 0 = clean, 1 = verification failures or JML errors.
log_status() {
  local log="$1"
  if grep -qE "^[^ ]+: error:|Operation not performed|catastrophic" "$log"; then
    return 1
  fi
  if grep -qE "^ *(Invalid|Timeout|Error): *[1-9]" "$log"; then
    return 1
  fi
  return 0
}
