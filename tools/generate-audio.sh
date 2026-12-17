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
from piper import PiperVoice, SynthesisConfig
tmp=Path(sys.argv[1])
voice=PiperVoice.load(str(tmp/'ilkiz.onnx'))
# Explicit Turkish IPA pronunciation, final H and no vowel after it.
# The previous free-text model sometimes vocalized the ending as 'Bismillaha'.
explicit='[[bismilˈlɑh]]'
phonemes=voice.phonemize(explicit)
flat=[p for sentence in phonemes for p in sentence]
assert ''.join(flat)=='bismilˈlɑh' and flat[-1]=='h', phonemes
assert all(p in voice.config.phoneme_id_map for p in flat), 'Unsupported IPA symbol'
print('Explicit Bismillah phonemes:', ''.join(flat))
for filename,text in [('bismillah',explicit),('full_charge','Elhamdülillah. Şarj yüzde yüz.')]:
    with wave.open(str(tmp/(filename+'.wav')), 'wb') as out:
        voice.synthesize_wav(text,out,syn_config=SynthesisConfig(noise_scale=0.45,noise_w_scale=0.45))
PY
for name in bismillah full_charge; do
  # Speech-focused compression and peak limiting: strong, clear, without clipping.
  ffmpeg -nostdin -hide_banner -loglevel error -y -i "$TMP/$name.wav" \
    -af 'highpass=f=70,acompressor=threshold=0.10:ratio=3:attack=5:release=90:makeup=2.5,alimiter=limit=0.94:level=false' \
    -ac 1 -ar 22050 -c:a pcm_s16le "app/src/main/res/raw/$name.wav"
done
python3 tools/check-audio.py
