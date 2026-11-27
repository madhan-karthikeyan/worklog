#!/bin/sh
# Dependency-free checks available with the installed Android Studio distribution.
# These do not replace an Android build or instrumentation tests.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
"$ROOT/scripts/offline-junit-check.sh"
"$ROOT/scripts/check-kotlin-syntax.sh"
python3 "$ROOT/scripts/check-sql.py"
"$ROOT/scripts/check-android-resources.sh"
