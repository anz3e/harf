#!/usr/bin/env bash
# Downloads the models built into voice typing that writes while you speak: the Urdu, Hindi and
# Marathi pack, the English, Russian and Ukrainian pack, and the voice detector. Run from anywhere
# before building. Without them the app still builds, and the same files can be added in Settings.
#
# tinyasr's models (Apache 2.0) come from https://huggingface.co/TelegramMessenger/TinyASR.
# The voice detector is Silero VAD (MIT). The revision and checksums are pinned.
set -euo pipefail

BASE="https://huggingface.co/TelegramMessenger/TinyASR/resolve/0b8ad96c026b90e3d47e20fa2b3d7b0c87a68239/models"
DEST="$(cd "$(dirname "$0")/.." && pwd)/java/assets/tinyasr"

fetch() { # file, sha256, asset name
    local out="$DEST/$3"
    if [ -f "$out" ] && echo "$2  $out" | sha256sum --check --status; then
        echo "$1 already in place"
        return
    fi
    curl --fail --silent --show-error --location --retry 5 --retry-delay 5 --output "$out.download" "$BASE/$1"
    if ! echo "$2  $out.download" | sha256sum --check --status; then
        rm -f "$out.download"
        echo "$1 has the wrong checksum, not using it" >&2
        exit 1
    fi
    mv "$out.download" "$out"
    echo "$1 saved to $out"
}

mkdir -p "$DEST"
# The names end in .pack so the Android build leaves the gzip data as it is (it unzips .gz assets).
fetch hi-mr-ur.tzf.gz e3e961db0dfb0fc7508b70015280a1e7aae97d5a458840ca08b7d475e59a94ed hi-mr-ur.tzf.pack
fetch en-ru-uk.tzf.gz 5215d4e6c90b9c119f1267862d83833ba5b6ea9c28c5df4ebefe4265e26f2f53 en-ru-uk.tzf.pack
fetch silero_vad.onnx.gz 4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13 silero_vad.onnx.pack
