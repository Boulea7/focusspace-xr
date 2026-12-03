#!/usr/bin/env python3
"""FocusSpace - deterministic synthetic wooden-fish (muyu) tap generator.

Renders the three woodfish timbres bundled with FocusSpace as 16-bit PCM mono
WAV (22050 Hz), each well under 60 KB:

  * woodfish_clear.wav - bright, crisp "clear" wooden knock (default)
  * woodfish_deep.wav  - low, resonant deep wooden knock
  * woodfish_bell.wav  - high inharmonic "qing" bell tick (引磬轻叮)

Every sound is synthesised from a short mallet-noise attack plus additive
pitched body partials with an exponential pitch drop and exponential decay.
Only the Python standard library and fixed seeds are used, so the artifacts are
byte-reproducible (the JVM ``AudioGeneratorReproTest`` regenerates into a temp
dir and compares bytes). Original FocusSpace work, MIT (Copyright (c) 2026
Boulea7); no third-party recording is used.

Usage:
    python3 -I tools/gen_woodfish.py [--out DIR]
"""

from __future__ import annotations

import argparse
import math
import os
import random
import struct
import sys
import wave

SAMPLE_RATE = 22050


def _write_wav(path: str, samples: list[float]) -> None:
    frames = bytearray()
    for value in samples:
        v = max(-1.0, min(1.0, value))
        frames += struct.pack("<h", int(round(v * 32767.0)))
    with wave.open(path, "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(2)
        wav.setframerate(SAMPLE_RATE)
        wav.writeframes(bytes(frames))


def _additive_body(
    n: int,
    partials: list[tuple[float, float]],
    f_start: float,
    f_end: float,
    glide_seconds: float,
    decay_tau: float,
    attack_seconds: float = 0.002,
) -> list[float]:
    """Additive wooden body with an exponential pitch glide and decay."""
    out = [0.0] * n
    phase = 0.0
    glide_samples = max(1, int(glide_seconds * SAMPLE_RATE))
    for i in range(n):
        t = i / SAMPLE_RATE
        # Exponential pitch glide from f_start to f_end over glide_seconds.
        if i < glide_samples:
            k = i / glide_samples
            freq = f_start * (f_end / f_start) ** k
        else:
            freq = f_end
        phase += 2.0 * math.pi * freq / SAMPLE_RATE

        attack = min(1.0, t / max(attack_seconds, 1e-6))
        envelope = math.exp(-t / decay_tau) * attack
        body = 0.0
        for ratio, gain in partials:
            body += gain * math.sin(phase * ratio)
        out[i] = body * envelope
    return out


def _mallet_attack(n: int, seed: int, decay_tau: float = 0.006, gain: float = 0.5) -> list[float]:
    """Short filtered-ish noise transient for the mallet strike."""
    rng = random.Random(seed)
    out = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        env = math.exp(-t / decay_tau)
        # Slight one-pole smoothing of the raw noise softens the attack.
        white = rng.uniform(-1.0, 1.0)
        out[i] = white * env * gain
    return out


def _mix(*layers: list[float]) -> list[float]:
    n = max(len(layer) for layer in layers)
    mixed = [0.0] * n
    for layer in layers:
        for i, value in enumerate(layer):
            mixed[i] += value
    peak = max((abs(v) for v in mixed), default=0.0)
    if peak > 1e-9:
        target = 0.89
        mixed = [v * (target / peak) for v in mixed]
    return mixed


def generate_clear() -> list[float]:
    n = int(0.32 * SAMPLE_RATE)
    body = _additive_body(
        n=n,
        partials=[(1.0, 1.0), (2.0, 0.32), (2.76, 0.16), (4.1, 0.07)],
        f_start=920.0,
        f_end=610.0,
        glide_seconds=0.10,
        decay_tau=0.105,
    )
    attack = _mallet_attack(n, seed=7101, decay_tau=0.0045, gain=0.55)
    return _mix(body, attack)


def generate_deep() -> list[float]:
    n = int(0.55 * SAMPLE_RATE)
    body = _additive_body(
        n=n,
        partials=[(1.0, 1.0), (2.01, 0.28), (3.02, 0.12), (4.08, 0.05)],
        f_start=300.0,
        f_end=168.0,
        glide_seconds=0.18,
        decay_tau=0.23,
    )
    attack = _mallet_attack(n, seed=7102, decay_tau=0.008, gain=0.5)
    return _mix(body, attack)


def generate_bell() -> list[float]:
    n = int(0.70 * SAMPLE_RATE)
    # Inharmonic metallic partials of a small qing / bell tick.
    body = _additive_body(
        n=n,
        partials=[(1.0, 1.0), (2.0, 0.42), (2.74, 0.30), (5.40, 0.16), (8.9, 0.06)],
        f_start=1568.0,
        f_end=1520.0,
        glide_seconds=0.12,
        decay_tau=0.30,
        attack_seconds=0.0015,
    )
    attack = _mallet_attack(n, seed=7103, decay_tau=0.0035, gain=0.35)
    return _mix(body, attack)


def default_out_dir() -> str:
    here = os.path.dirname(os.path.abspath(__file__))
    return os.path.normpath(os.path.join(here, "..", "app", "src", "main", "assets", "audio"))


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate FocusSpace woodfish timbre WAV assets")
    parser.add_argument("--out", default=default_out_dir(), help="output directory")
    args = parser.parse_args(argv)
    os.makedirs(args.out, exist_ok=True)

    assets = {
        "woodfish_clear.wav": generate_clear(),
        "woodfish_deep.wav": generate_deep(),
        "woodfish_bell.wav": generate_bell(),
    }
    for name, samples in assets.items():
        path = os.path.join(args.out, name)
        _write_wav(path, samples)
        size = os.path.getsize(path)
        status = "OK" if size < 60_000 else "TOO LARGE"
        print(f"wrote {path} ({size} bytes, {len(samples)} samples) [{status}]")
    return 0


if __name__ == "__main__":
    sys.exit(main())
