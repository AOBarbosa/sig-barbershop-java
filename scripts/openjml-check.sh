#!/usr/bin/env bash
# Kept for compatibility (E1-4 placeholder): the verification now lives in verify-all.sh.
exec "$(dirname "$0")/verify-all.sh" "$@"
