#!/usr/bin/env bash
# Delivery zip (E7-3, issue #42): dist/sig-barbershop-java-YYYYMMDD.zip with one top folder
# sig-barbershop-java/. Contains the sources, tests, specs, scripts, docs (docs/entrega included)
# and db/; never target/, .git, dist/, verification logs, IDE files or other ignored files.
# The file list comes from git (tracked + new files not ignored by .gitignore); without git, a
# find with the same exclusions is used.
#
#   scripts/package.sh          build the zip
#   scripts/package.sh --test   build it, extract it into an empty temporary folder and run
#                               mvn clean test + scripts/verify-all.sh there (needs OPENJML_HOME)
#
# Exit: 0 OK, 1 the test of the extracted zip failed, 2 missing tool.
set -uo pipefail
cd "$(dirname "$0")/.."

NAME="sig-barbershop-java"
ZIP="dist/$NAME-$(date +%Y%m%d).zip"
STAGE="$(mktemp -d)"
TEST_DIR=""
cleanup() { rm -rf "$STAGE" ${TEST_DIR:+"$TEST_DIR"}; }
trap cleanup EXIT

list_files() {
  if git rev-parse --is-inside-work-tree > /dev/null 2>&1; then
    git ls-files --cached --others --exclude-standard
  else
    find . -type f \
      -not -path './.git/*' -not -path './target/*' -not -path './dist/*' \
      -not -path './.idea/*' -not -path './.vscode/*' -not -path './.settings/*' \
      -not -path './docs/verification/logs/*.log' \
      -not -name '*.zip' -not -name '*.iml' -not -name '.DS_Store' -not -name '.env' \
      | sed 's#^\./##'
  fi
}

mkdir -p "$STAGE/$NAME" dist
COUNT=0
while IFS= read -r f; do
  [ -f "$f" ] || continue                      # deleted in the working tree
  case "$f" in
    target/*|dist/*|*.zip|docs/verification/logs/*.log) continue ;;
  esac
  mkdir -p "$STAGE/$NAME/$(dirname "$f")"
  cp -p "$f" "$STAGE/$NAME/$f"
  COUNT=$((COUNT + 1))
done < <(list_files)
chmod +x "$STAGE/$NAME"/scripts/*.sh 2> /dev/null

rm -f "$ZIP"
if command -v zip > /dev/null; then
  (cd "$STAGE" && zip -qr -X "$OLDPWD/$ZIP" "$NAME")
elif command -v jar > /dev/null; then
  jar --create --no-manifest --file "$ZIP" -C "$STAGE" "$NAME"   # JDK fallback (no exec bits)
else
  echo "neither zip nor jar found"
  exit 2
fi
echo "== $ZIP: $COUNT files, $(du -h "$ZIP" | cut -f1)"

[ "${1:-}" = "--test" ] || exit 0

# ---- test the zip in an empty folder, as the professor would
TEST_DIR="$(mktemp -d)"
echo "== extracting into $TEST_DIR"
if command -v unzip > /dev/null; then
  unzip -q "$ZIP" -d "$TEST_DIR"
else
  (cd "$TEST_DIR" && jar --extract --file "$OLDPWD/$ZIP")
fi
cd "$TEST_DIR/$NAME" || exit 1
for leftover in target .git dist; do
  if [ -e "$leftover" ]; then echo "zip contains $leftover/"; exit 1; fi
done

echo "== mvn clean test"
if ! mvn -q clean test > mvn-test.log 2>&1; then
  tail -30 mvn-test.log
  echo "PACKAGE TEST FAILED: mvn clean test"
  exit 1
fi
echo "   OK"

if [ -z "${OPENJML_HOME:-}" ]; then
  echo "== OPENJML_HOME not set: scripts/verify-all.sh skipped"
  echo "PACKAGE TEST OK (without OpenJML)"
  exit 0
fi
echo "== scripts/verify-all.sh"
if ! bash scripts/verify-all.sh; then
  echo "PACKAGE TEST FAILED: verify-all.sh"
  exit 1
fi
echo "PACKAGE TEST OK"
