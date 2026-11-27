#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
COMMIT=074f1f3f730c1d17f34645d62c1859c74bedbdd8
if [ ! -d "$ROOT/native/llama.cpp/.git" ]; then
    git clone https://github.com/ggml-org/llama.cpp.git "$ROOT/native/llama.cpp"
    git -C "$ROOT/native/llama.cpp" checkout "$COMMIT"
fi
[ "$(git -C "$ROOT/native/llama.cpp" rev-parse HEAD)" = "$COMMIT" ] || { echo "Unexpected llama.cpp version" >&2; exit 1; }
JAVA_HOME=${JAVA_HOME:-$ROOT/.tooling/jdk}
export JAVA_HOME
cmake -S "$ROOT/native" -B "$ROOT/native/build/desktop" -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build "$ROOT/native/build/desktop" --parallel 2
if [ "${1:-}" = "--android" ]; then
    SDK=${ANDROID_HOME:-$HOME/Android/Sdk}
    cmake -S "$ROOT/native" -B "$ROOT/native/build/android" -G Ninja -DCMAKE_BUILD_TYPE=Release -DCMAKE_TOOLCHAIN_FILE="$SDK/ndk/30.0.16248370/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static
    cmake --build "$ROOT/native/build/android" --parallel 2
    mkdir -p "$ROOT/app/src/main/jniLibs/arm64-v8a"
    cp "$ROOT/native/build/android/libworklog_llama.so" "$ROOT/app/src/main/jniLibs/arm64-v8a/"
fi
