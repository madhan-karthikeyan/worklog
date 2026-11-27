#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
if [ -z "${JAVA_HOME:-}" ] && [ -x "$ROOT/.tooling/jdk/bin/java" ]; then
    JAVA_HOME="$ROOT/.tooling/jdk"
    export JAVA_HOME
fi
if [ -z "${JAVA_HOME:-}" ] && [ -x /opt/android-studio/jbr/bin/java ]; then
    JAVA_HOME=/opt/android-studio/jbr
    export JAVA_HOME
fi
if [ -z "${ANDROID_HOME:-}" ] && [ -d "$HOME/Android/Sdk" ]; then
    ANDROID_HOME="$HOME/Android/Sdk"
    export ANDROID_HOME
fi
# A repository-local cache also works when the task cannot write to ~/.gradle.
GRADLE_USER_HOME="${GRADLE_USER_HOME:-$ROOT/.gradle-user-home}"
export GRADLE_USER_HOME
exec "$ROOT/gradlew" "$@"

