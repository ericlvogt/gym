"""Synthesise the kalimba rest-timer cues as WAV files for the app.

cue_first.wav rings twice (the 1:30 cue, first Exercise); cue_second.wav rings
three times (the 0:00 cue, second Exercise). Each ring is the "kalimba run" Eric
picked on the phone test page: D5, F#5, A5 plucked 0.2 s apart.
Run: python -I android/tools/make_cues.py
"""
import math, struct, wave
from pathlib import Path

RATE = 44100
OUT = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res" / "raw"
GAP = 1.1  # seconds between rings


def ring(buf, start):
    for k, f in enumerate((587.33, 739.99, 880.0)):
        t0 = start + k * 0.2
        for i in range(int(RATE * 1.4)):
            t = i / RATE
            env = min(1.0, t / 0.003) * math.exp(-t / 0.32)
            tine = math.sin(2 * math.pi * f * t) + 0.07 * math.exp(-t / 0.04) * math.sin(2 * math.pi * f * 5.9 * t)
            j = int((t0 + t) * RATE)
            if j < len(buf):
                buf[j] += 0.3 * env * tine


def write(name, rings):
    n = int(RATE * ((rings - 1) * GAP + 1.8))
    buf = [0.0] * n
    for r in range(rings):
        ring(buf, r * GAP)
    peak = max(abs(x) for x in buf)
    # gentle soft-clip after normalising, so the cue is loud enough over music without harshness
    out = [math.tanh(1.6 * x / peak) / math.tanh(1.6) * 0.95 for x in buf]
    fade = int(RATE * 0.05)
    for i in range(fade):
        out[-1 - i] *= i / fade
    OUT.mkdir(parents=True, exist_ok=True)
    with wave.open(str(OUT / name), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, x)) * 32767)) for x in out))
    print(name, f"{n / RATE:.2f}s")


write("cue_first.wav", 2)
write("cue_second.wav", 3)
