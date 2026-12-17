#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p app/src/main/res/raw
# The neural model is only used on the build machine. Nothing is downloaded by
# the Android app. Source: MIT-labelled Turkish female VITS / Piper model.
BASE='https://huggingface.co/ilkeraktuna/piper-tts-tr-ilkiz-medium/resolve/3bfde6f'
curl --fail --location --retry 3 --retry-all-errors --connect-timeout 20 "$BASE/ilkiz.onnx?download=true" -o "$TMP/ilkiz.onnx"
curl --fail --location --retry 3 --retry-all-errors --connect-timeout 20 "$BASE/ilkiz.onnx.json" -o "$TMP/ilkiz.onnx.json"
python3 - "$TMP" <<'PY'
import sys,wave
from pathlib import Path
from piper import PiperVoice
tmp=Path(sys.argv[1])
voice=PiperVoice.load(str(tmp/'ilkiz.onnx'))
for filename,text in [('bismillah','Bismillah.'),('full_charge','Elhamdülillah. Şarj yüzde yüz.')]:
    with wave.open(str(tmp/(filename+'.wav')), 'wb') as out:
        voice.synthesize_wav(text,out)
PY
for name in bismillah full_charge; do
  # Speech-focused compression and peak limiting: strong, clear, without clipping.
  ffmpeg -nostdin -hide_banner -loglevel error -y -i "$TMP/$name.wav" \
    -af 'highpass=f=70,acompressor=threshold=0.10:ratio=3:attack=5:release=90:makeup=2.5,alimiter=limit=0.94:level=false' \
    -ac 1 -ar 22050 -c:a pcm_s16le "app/src/main/res/raw/$name.wav"
done
python3 tools/check-audio.py
