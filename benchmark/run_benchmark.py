#!/usr/bin/env python3
"""
Phase 9 offline ASR benchmark over 22 synthetic WAV recordings using
the exact sherpa-onnx Whisper Tiny INT8 + Silero VAD models bundled in CallRakshak.
"""

import json
import os
import struct
import subprocess
import time
import tracemalloc
import wave
from pathlib import Path

import sherpa_onnx

ROOT = Path(__file__).resolve().parent.parent
DATASET_PATH = ROOT / "benchmark" / "dataset_20.json"
AUDIO_DIR = ROOT / "benchmark" / "audio_samples"
RESULTS_PATH = ROOT / "benchmark" / "benchmark_results.json"
MODELS_DIR = ROOT / "app" / "src" / "main" / "assets" / "models"


def synthesize_wavs(items):
    AUDIO_DIR.mkdir(parents=True, exist_ok=True)
    ps_lines = [
        "Add-Type -AssemblyName System.Speech",
        "$synth = New-Object System.Speech.Synthesis.SpeechSynthesizer",
        "$synth.Rate = 0",
    ]
    for item in items:
        wav_path = AUDIO_DIR / f"sample_{item['id']:02d}.wav"
        escaped_text = item["text"].replace('"', '`"')
        ps_lines.append(f'$synth.SetOutputToWaveFile("{wav_path}")')
        ps_lines.append(f'$synth.Speak("{escaped_text}")')
    ps_lines.append("$synth.Dispose()")
    subprocess.run(
        ["powershell", "-NoProfile", "-Command", "\n".join(ps_lines)],
        check=True,
    )


def load_wav_mono_float(path: Path):
    with wave.open(str(path), "rb") as w:
        sr = w.getframerate()
        nc = w.getnchannels()
        raw = w.readframes(w.getnframes())
    ints = struct.unpack(f"<{len(raw) // 2}h", raw)
    samples = [ints[i] / 32768.0 for i in range(0, len(ints), nc)]
    return sr, samples


def word_recall(reference: str, hypothesis: str) -> float:
    ref_words = [w.strip(".,!?;:").lower() for w in reference.split() if w.strip(".,!?;:")]
    hyp_words = set(w.strip(".,!?;:").lower() for w in hypothesis.split() if w.strip(".,!?;:"))
    if not ref_words:
        return 1.0
    hits = sum(1 for w in ref_words if w in hyp_words)
    return hits / len(ref_words)


def main():
    items = json.loads(DATASET_PATH.read_text(encoding="utf-8"))
    synthesize_wavs(items)

    tracemalloc.start()
    t_init_start = time.time()
    recognizer = sherpa_onnx.OfflineRecognizer.from_whisper(
        encoder=str(MODELS_DIR / "whisper-tiny" / "tiny-encoder.int8.onnx"),
        decoder=str(MODELS_DIR / "whisper-tiny" / "tiny-decoder.int8.onnx"),
        tokens=str(MODELS_DIR / "whisper-tiny" / "tiny-tokens.txt"),
        num_threads=2,
        language="",
    )
    init_ms = (time.time() - t_init_start) * 1000.0

    results = []
    latencies = []
    recalls = []

    for item in items:
        wav_path = AUDIO_DIR / f"sample_{item['id']:02d}.wav"
        sr, samples = load_wav_mono_float(wav_path)
        t0 = time.time()
        stream = recognizer.create_stream()
        stream.accept_waveform(sr, samples)
        recognizer.decode_stream(stream)
        dt_ms = (time.time() - t0) * 1000.0
        hyp = stream.result.text.strip()
        rec = word_recall(item["text"], hyp)

        latencies.append(dt_ms)
        recalls.append(rec)
        results.append(
            {
                "id": item["id"],
                "category": item["category"],
                "is_scam": item["is_scam"],
                "speaker": item["speaker"],
                "reference_text": item["text"],
                "asr_text": hyp,
                "asr_latency_ms": round(dt_ms, 1),
                "word_recall": round(rec, 3),
                "detected_lang": stream.result.lang,
            }
        )

    _, peak_py_bytes = tracemalloc.get_traced_memory()
    tracemalloc.stop()

    summary = {
        "total_samples": len(results),
        "model_init_ms": round(init_ms, 1),
        "avg_asr_latency_ms": round(sum(latencies) / len(latencies), 1),
        "max_asr_latency_ms": round(max(latencies), 1),
        "min_asr_latency_ms": round(min(latencies), 1),
        "avg_word_recall": round(sum(recalls) / len(recalls), 3),
        "python_traced_peak_mb": round(peak_py_bytes / (1024 * 1024), 2),
        "samples": results,
    }
    RESULTS_PATH.write_text(json.dumps(summary, indent=2), encoding="utf-8")
    print(
        f"Benchmarked {len(results)} WAVs | init={summary['model_init_ms']}ms | "
        f"avg_latency={summary['avg_asr_latency_ms']}ms | max_latency={summary['max_asr_latency_ms']}ms | "
        f"avg_word_recall={summary['avg_word_recall']}"
    )


if __name__ == "__main__":
    main()
