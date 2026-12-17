"""Validate complete mono PCM assets (non-silent, high level, no clipping)."""
from pathlib import Path
import math
import array
import wave

for name in ("bismillah","full_charge"):
    path=Path("app/src/main/res/raw")/(name+".wav")
    with wave.open(str(path),"rb") as w:
        assert w.getnchannels()==1 and w.getsampwidth()==2 and w.getframerate()==22050
        samples=array.array("h",w.readframes(w.getnframes()))
    assert 0.4 < len(samples)/22050 < 20
    peak=max(abs(s) for s in samples)/32768
    rms=math.sqrt(sum(s*s for s in samples)/len(samples))/32768
    assert 0.35 < peak < 0.99, f"{name} peak outside safe target: {peak}"
    assert rms>0.025, f"{name} is too quiet"
    print(f"{name}: {len(samples)/22050:.2f}s, peak={20*math.log10(peak):.1f} dBFS, RMS={20*math.log10(rms):.1f} dBFS")
