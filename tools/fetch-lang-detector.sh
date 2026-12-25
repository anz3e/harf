#!/usr/bin/env bash
# Downloads the small Whisper model that tells English and Urdu speech apart for voice input.
# Run from anywhere before building. Without it the app still builds and works, but every
# dictation goes to the voice model of the keyboard's first language.
#
# The file is OpenAI's multilingual Whisper tiny (MIT), as quantized by the whisper.cpp project.
# The threshold in VoiceLanguageRouter.kt was measured with exactly this file.
set -euo pipefail

URL="https://huggingface.co/ggerganov/whisper.cpp/resolve/5359861c739e955e79d9a303bcbc70fb988958b1/ggml-tiny-q5_1.bin"
SHA256="818710568da3ca15689e31a743197b520007872ff9576237bda97bd1b469c3d7"

# The name ends in .tflite so the build stores it uncompressed and it can be memory-mapped.
DEST="$(cd "$(dirname "$0")/.." && pwd)/voiceinput-shared/src/main/assets/lang_detect_tiny_q5_1.bin.not.tflite"

matches() { echo "$SHA256  $1" | sha256sum --check --status; }

if [ -f "$DEST" ] && matches "$DEST"; then
    echo "Language detector already in place"
    exit 0
fi

mkdir -p "$(dirname "$DEST")"
TMP="$DEST.download"
trap 'rm -f "$TMP"' EXIT
curl --fail --silent --show-error --location --retry 5 --retry-delay 5 --output "$TMP" "$URL"
if ! matches "$TMP"; then
    echo "The language detector's checksum is wrong, not using it" >&2
    exit 1
fi
mv "$TMP" "$DEST"
echo "Language detector saved to $DEST"
