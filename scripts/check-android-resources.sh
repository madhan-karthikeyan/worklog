#!/bin/sh
# Links real Android resources against the installed SDK; does not compile app code.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
AAPT="$SDK/build-tools/36.0.0/aapt2"
PLATFORM="$SDK/platforms/android-37/android.jar"
if [ ! -f "$PLATFORM" ]; then PLATFORM="$SDK/platforms/android-37.0/android.jar"; fi
TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT HUP INT TERM
python3 - "$ROOT/app/src/main/AndroidManifest.xml" "$TEMP/AndroidManifest.xml" <<'PY'
import sys
import xml.etree.ElementTree as ET
ET.register_namespace('android', 'http://schemas.android.com/apk/res/android')
manifest = ET.parse(sys.argv[1])
# Gradle normally injects the namespace during manifest processing.
manifest.getroot().set('package', 'com.worklog.app')
manifest.write(sys.argv[2], encoding='utf-8', xml_declaration=True)
PY
"$AAPT" compile --dir "$ROOT/app/src/main/res" -o "$TEMP/resources.zip"
"$AAPT" link -I "$PLATFORM" --manifest "$TEMP/AndroidManifest.xml" \
    --min-sdk-version 26 --target-sdk-version 36 -o "$TEMP/resources.apk" "$TEMP/resources.zip"
"$AAPT" dump permissions "$TEMP/resources.apk"
printf 'PASS: Android resources compiled and linked with AAPT2 (not application compilation)\n'
