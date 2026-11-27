#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
MODEL=qwen2.5-1.5b-instruct-q4_k_m.gguf
REVISION=91cad51170dc346986eccefdc2dd33a9da36ead9
HASH=6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e
mkdir -p "$ROOT/models"
if [ ! -f "$ROOT/models/$MODEL" ]; then
    curl -fL --retry 2 "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/$REVISION/$MODEL" -o "$ROOT/models/$MODEL.part"
    mv "$ROOT/models/$MODEL.part" "$ROOT/models/$MODEL"
fi
printf '%s  %s\n' "$HASH" "$ROOT/models/$MODEL" | sha256sum -c -
curl -fsSL "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/$REVISION/LICENSE" -o "$ROOT/models/LICENSE.Qwen.txt"
echo "Model downloaded separately from the app. Import it from Worklog Settings."
