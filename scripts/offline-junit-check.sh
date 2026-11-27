#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
KOTLIN_DIR="${KOTLIN_COMPILER_HOME:-/opt/android-studio/plugins/Kotlin/kotlinc}"
STUDIO_LIB="${STUDIO_LIB:-/opt/android-studio/lib}"
JAVA_HOME="${JAVA_HOME:-/opt/android-studio/jbr}"
export JAVA_HOME
TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT HUP INT TERM
"$KOTLIN_DIR/bin/kotlinc" "$ROOT/app/src/main/java/com/worklog/app/domain/model/Models.kt" \
    "$ROOT/app/src/main/java/com/worklog/app/domain/model/Validation.kt" \
    "$ROOT/app/src/test/java/com/worklog/app/domain/EntryValidationTest.kt" \
    -classpath "$STUDIO_LIB/junit4.jar:$STUDIO_LIB/testFramework.jar" -jvm-target 17 -d "$TEMP/tests.jar"
"$JAVA_HOME/bin/java" -cp "$TEMP/tests.jar:$KOTLIN_DIR/lib/kotlin-stdlib.jar:$STUDIO_LIB/junit4.jar:$STUDIO_LIB/testFramework.jar" \
    org.junit.runner.JUnitCore com.worklog.app.domain.EntryValidationTest
