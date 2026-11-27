#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$ROOT"
./scripts/gradle.sh :shared:desktopTest :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :desktopApp:createDistributable --max-workers=2
if [ "${1:-}" = "--device" ]; then
    ./scripts/gradle.sh :app:connectedDebugAndroidTest
fi

