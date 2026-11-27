#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$ROOT"
: "${WORKLOG_KEYSTORE:?Set WORKLOG_KEYSTORE and signing passwords for a signed release}"
: "${WORKLOG_STORE_PASSWORD:?Set WORKLOG_STORE_PASSWORD}"
: "${WORKLOG_KEY_ALIAS:?Set WORKLOG_KEY_ALIAS}"
: "${WORKLOG_KEY_PASSWORD:?Set WORKLOG_KEY_PASSWORD}"
./scripts/build-native.sh --android
./scripts/gradle.sh :app:assembleRelease :desktopApp:createDistributable --max-workers=2
mkdir -p artifacts/release-1.0.0
cp app/build/outputs/apk/release/app-release.apk artifacts/release-1.0.0/Worklog-1.0.0-android-arm64.apk
cp LICENSE artifacts/release-1.0.0/LICENSE
cp native/llama.cpp/LICENSE artifacts/release-1.0.0/LICENSE.llama.cpp.txt
cp LICENSE desktopApp/build/compose/binaries/main/app/Worklog/lib/app/LICENSE.Worklog.txt
cp native/llama.cpp/LICENSE desktopApp/build/compose/binaries/main/app/Worklog/lib/app/LICENSE.llama.cpp.txt
cp docs/THIRD_PARTY_NOTICES.md desktopApp/build/compose/binaries/main/app/Worklog/lib/app/THIRD_PARTY_NOTICES.md
tar -czf artifacts/release-1.0.0/Worklog-1.0.0-linux-x64.tar.gz -C desktopApp/build/compose/binaries/main/app Worklog
cp docs/THIRD_PARTY_NOTICES.md artifacts/release-1.0.0/THIRD_PARTY_NOTICES.md
(cd artifacts/release-1.0.0 && sha256sum Worklog-1.0.0-android-arm64.apk Worklog-1.0.0-linux-x64.tar.gz LICENSE LICENSE.llama.cpp.txt THIRD_PARTY_NOTICES.md > SHA256SUMS)
