"""Synthesise the rest-timer cue sounds as WAV files for the app.

Each sound comes in two files: <key>_1.wav rings twice (the 1:30 cue, first Exercise) and
<key>_2.wav rings three times (the 0:00 cue, second Exercise). Eric picks one in the app.
Run: python -I android/tools/make_cues.py
"""
import math, random, struct, wave
from pathlib import Path

RATE = 44100
OUT = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res" / "raw"


def tone(buf, t0, f, peak, decay, attack=0.004, partials=((1, 1.0),)):
    for i in range(int(RATE * decay * 5)):
        t = i / RATE
        env = min(1.0, t / attack) * math.exp(-t / decay)
        j = int((t0 + t) * RATE)
        if j >= len(buf): break
        buf[j] += peak * env * sum(a * math.sin(2 * math.pi * f * m * t) for m, a in partials)


def kalimba(buf, t0):
    for k, f in enumerate((587.33, 739.99, 880.0)):
        tone(buf, t0 + k * 0.2, f, 0.3, 0.32, 0.003, ((1, 1.0), (5.9, 0.07)))

def chime(buf, t0):          # two soft notes, high then low
    tone(buf, t0, 659.25, 0.35, 0.35, 0.01, ((1, 1.0), (2, 0.08)))
    tone(buf, t0 + 0.22, 523.25, 0.35, 0.45, 0.01, ((1, 1.0), (2, 0.08)))

def bell(buf, t0):           # short low bell
    tone(buf, t0, 392.0, 0.4, 0.4, 0.005, ((1, 1.0), (2.0, 0.3), (2.76, 0.18), (5.4, 0.05)))

def tok(buf, t0):            # woodblock knock
    tone(buf, t0, 820.0, 0.6, 0.04, 0.001, ((1, 1.0), (2.3, 0.3)))
    rnd = random.Random(7)
    for i in range(int(RATE * 0.03)):
        j = int(t0 * RATE) + i
        if j < len(buf): buf[j] += 0.15 * (rnd.random() * 2 - 1) * (1 - i / (RATE * 0.03)) ** 3

def tick(buf, t0):           # very short, soft tick
    tone(buf, t0, 1500.0, 0.35, 0.012, 0.001)

# key: (sound, seconds between rings)
SOUNDS = {"kalimba": (kalimba, 1.1), "chime": (chime, 0.8), "bell": (bell, 0.7), "tok": (tok, 0.35), "tick": (tick, 0.3)}


def write(name, fn, gap, rings):
    n = int(RATE * ((rings - 1) * gap + 1.6))
    buf = [0.0] * n
    for r in range(rings): fn(buf, 0.02 + r * gap)
    peak = max(abs(x) for x in buf) or 1
    out = [math.tanh(1.6 * x / peak) / math.tanh(1.6) * 0.9 for x in buf]
    last = max(i for i, x in enumerate(out) if abs(x) > 0.002) + int(RATE * 0.05)
    out = out[:last]
    fade = int(RATE * 0.03)
    for i in range(min(fade, len(out))): out[-1 - i] *= i / fade
    with wave.open(str(OUT / name), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, x)) * 32767)) for x in out))
    print(name, f"{len(out) / RATE:.2f}s")


OUT.mkdir(parents=True, exist_ok=True)
for old in ("cue_first.wav", "cue_second.wav"):
    (OUT / old).unlink(missing_ok=True)
for key, (fn, gap) in SOUNDS.items():
    write(f"cue_{key}_1.wav", fn, gap, 2)
    write(f"cue_{key}_2.wav", fn, gap, 3)
