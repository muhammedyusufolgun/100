#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p app/src/main/res/raw
# Different Turkish neural voice, with a CC0 source dataset. Model download is
# build-time only; the Android app contains just the two finished recordings.
BASE='https://huggingface.co/rhasspy/piper-voices/resolve/e96841a85b3d633fbeb735addfdd73c2bdf091bb/tr/tr_TR/fahrettin/medium'
MODEL='tr_TR-fahrettin-medium.onnx'
curl --fail --location --retry 3 --retry-all-errors --connect-timeout 20 "$BASE/$MODEL?download=true" -o "$TMP/voice.onnx"
curl --fail --location --retry 3 --retry-all-errors --connect-timeout 20 "$BASE/$MODEL.json" -o "$TMP/voice.onnx.json"
python3 - "$TMP" <<'PY'
import sys,wave
from pathlib import Path
import numpy as np
from piper import PiperVoice, SynthesisConfig
tmp=Path(sys.argv[1])
voice=PiperVoice.load(str(tmp/'voice.onnx'))
# Feed the phoneme IDs directly to the new neural voice: no word expansion,
# no text punctuation, no appended vowel, no empty split sentence.
# Turkish Bismillah ends on the unvoiced H, with final-syllable stress.
phonemes=list('bismilˈlɑh')
assert phonemes[-1]=='h'
assert all(p in voice.config.phoneme_id_map for p in phonemes), phonemes
ids=voice.phonemes_to_ids(phonemes)
print('Direct Bismillah phonemes:', ''.join(phonemes), 'IDs:', ids)
config=SynthesisConfig(length_scale=1.12,noise_scale=0.4,noise_w_scale=0.4)
audio=voice.phoneme_ids_to_audio(ids, config)
assert audio.ndim==1 and np.all(np.isfinite(audio))
audio=audio/max(float(np.max(np.abs(audio))),1e-8)*0.88
# Fade the very end of the model's trailing silence gently to suppress clicks.
fade=min(len(audio),int(voice.config.sample_rate*.025))
audio[-fade:]*=np.linspace(1,0,fade)
with wave.open(str(tmp/'bismillah.wav'),'wb') as out:
    out.setparams((1,2,voice.config.sample_rate,0,'NONE','not compressed'))
    out.writeframes(np.clip(audio*32767,-32767,32767).astype('<i2').tobytes())
with wave.open(str(tmp/'full_charge.wav'),'wb') as out:
    voice.synthesize_wav('Elhamdülillah. Şarj yüzde yüz.',out,
                         syn_config=SynthesisConfig(length_scale=1.06,noise_scale=0.45,noise_w_scale=0.45))
PY
for name in bismillah full_charge; do
  # Speech-focused compression and peak limiting: strong, clear, without clipping.
  ffmpeg -nostdin -hide_banner -loglevel error -y -i "$TMP/$name.wav" \
    -af 'highpass=f=70,acompressor=threshold=0.10:ratio=3:attack=5:release=90:makeup=2.5,alimiter=limit=0.94:level=false' \
    -ac 1 -ar 22050 -c:a pcm_s16le "app/src/main/res/raw/$name.wav"
done
python3 tools/check-audio.py
