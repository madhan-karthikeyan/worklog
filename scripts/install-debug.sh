#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$ROOT"
./scripts/gradle.sh :app:assembleDebug
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
ADB="$SDK/platform-tools/adb"
if [ ! -x "$ADB" ]; then ADB=adb; fi
"$ADB" -d install -r app/build/outputs/apk/debug/app-debug.apk
"$ADB" -d shell am start -n com.worklog.app/.MainActivity

