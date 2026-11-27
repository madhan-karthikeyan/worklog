#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
KOTLIN_DIR="${KOTLIN_COMPILER_HOME:-/opt/android-studio/plugins/Kotlin/kotlinc}"
JAVA_HOME="${JAVA_HOME:-/opt/android-studio/jbr}"
export JAVA_HOME
TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT HUP INT TERM
"$KOTLIN_DIR/bin/kotlinc" "$ROOT/scripts/CheckKotlinSyntax.kt" \
    -classpath "$KOTLIN_DIR/lib/kotlin-compiler.jar" -jvm-target 17 -d "$TEMP/syntax.jar"
"$JAVA_HOME/bin/java" -cp "$TEMP/syntax.jar:$KOTLIN_DIR/lib/*" CheckKotlinSyntaxKt "$ROOT"

