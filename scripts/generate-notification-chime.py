#!/usr/bin/env python3
"""Generate the Termux notification chime as an Ogg Vorbis file.

The sound is synthesised from first principles with the Python standard library
only (no downloaded samples, no third-party audio code). Three soft, ascending
marimba-like notes (C6, E6, G6) start 120 ms apart. Each note has a 5 ms linear
attack and an exponential decay, and the whole clip is at most 0.8 s long with
its peak normalised to -6 dBFS, mono, 44.1 kHz.

The WAV intermediate is written to a temporary directory and encoded to Ogg
Vorbis by ffmpeg (libvorbis).

Usage:
    python3 scripts/generate-notification-chime.py OUTPUT.ogg [--ffmpeg PATH]
"""

import argparse
import math
import os
import shutil
import struct
import subprocess
import sys
import tempfile
import wave

SAMPLE_RATE = 44100
PEAK_DBFS = -6.0
NOTE_FREQUENCIES_HZ = (1046.5, 1318.5, 1568.0)  # C6, E6, G6
NOTE_ONSET_SECONDS = (0.0, 0.12, 0.24)
ATTACK_SECONDS = 0.005
DECAY_TIME_CONSTANT_SECONDS = 0.14
CLIP_SECONDS = 0.74  # last onset + tail; must stay <= 0.8 s
FADE_OUT_SECONDS = 0.01
SECOND_PARTIAL_GAIN = 0.12
SECOND_PARTIAL_DECAY_SECONDS = 0.05


def note_sample(time_seconds: float, frequency_hz: float) -> float:
    """Return one note's amplitude at a time measured from its onset."""
    if time_seconds < 0.0:
        return 0.0
    attack = min(1.0, time_seconds / ATTACK_SECONDS)
    body = math.exp(-time_seconds / DECAY_TIME_CONSTANT_SECONDS)
    fundamental = math.sin(2.0 * math.pi * frequency_hz * time_seconds)
    overtone = SECOND_PARTIAL_GAIN * math.exp(-time_seconds / SECOND_PARTIAL_DECAY_SECONDS) * math.sin(
        2.0 * math.pi * 2.0 * frequency_hz * time_seconds)
    return attack * body * (fundamental + overtone)


def render_samples() -> list:
    """Return the mixed clip as floats, normalised to the requested peak level."""
    frame_count = int(round(CLIP_SECONDS * SAMPLE_RATE))
    samples = []
    for index in range(frame_count):
        time_seconds = index / SAMPLE_RATE
        value = 0.0
        for onset, frequency in zip(NOTE_ONSET_SECONDS, NOTE_FREQUENCIES_HZ):
            value += note_sample(time_seconds - onset, frequency)
        remaining = CLIP_SECONDS - time_seconds
        value *= min(1.0, remaining / FADE_OUT_SECONDS)
        samples.append(value)
    current_peak = max(abs(value) for value in samples)
    target_peak = 10.0 ** (PEAK_DBFS / 20.0)
    scale = target_peak / current_peak
    return [value * scale for value in samples]


def write_wav(path: str, samples: list) -> None:
    with wave.open(path, "wb") as wav_file:
        wav_file.setnchannels(1)
        wav_file.setsampwidth(2)
        wav_file.setframerate(SAMPLE_RATE)
        frames = b"".join(struct.pack("<h", int(round(value * 32767))) for value in samples)
        wav_file.writeframes(frames)


def encode_ogg(ffmpeg: str, wav_path: str, ogg_path: str) -> None:
    subprocess.run(
        [ffmpeg, "-hide_banner", "-loglevel", "error", "-y", "-i", wav_path,
         "-c:a", "libvorbis", "-q:a", "4", "-ac", "1", "-ar", str(SAMPLE_RATE), ogg_path],
        check=True,
    )


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("output", help="path of the .ogg file to write")
    parser.add_argument("--ffmpeg", default="ffmpeg", help="ffmpeg executable (default: ffmpeg on PATH)")
    args = parser.parse_args()

    ffmpeg = shutil.which(args.ffmpeg) or args.ffmpeg
    if not os.path.exists(ffmpeg) and shutil.which(ffmpeg) is None:
        print(f"ffmpeg not found: {args.ffmpeg}", file=sys.stderr)
        return 1

    work_dir = tempfile.mkdtemp(prefix="termux-chime-")
    try:
        wav_path = os.path.join(work_dir, "termux_notification_chime.wav")
        write_wav(wav_path, render_samples())
        encode_ogg(ffmpeg, wav_path, args.output)
    finally:
        shutil.rmtree(work_dir, ignore_errors=True)
    print(f"wrote {args.output}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
