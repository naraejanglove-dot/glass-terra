#!/usr/bin/env python3
"""GLASS TERRA 앰비언트 BGM 루프 생성 스크립트 (v2.9 §10).

`tools/bgm_src/*.mp3` (music 도구로 만든 60초 인스트루멘탈 원본)을 읽어
이음매가 자연스러운 **무한 반복용 OGG Vorbis** 두 곡을 만든다.

    python3 tools/generate_bgm.py

- `bgm_greenhouse.ogg` — 햇살 온실·도감·스테이지 선택용 (따뜻하고 편안한 피아노·현악·유리 차임)
- `bgm_puzzle.ogg`     — 퍼즐 플레이용 (조금 더 리듬감 있는 마림바·하프 플럭·유리 차임)

루프 이음매: 원본에서 [시작 offset, 시작+L+F] 구간을 잘라 마지막 F(3초)를
곡 앞부분과 동일 파워(eq-power) 크로스페이드해서 끝→처음이 매끄럽게 이어진다.
출력은 44.1kHz 스테레오 OGG(q3).
"""
from __future__ import annotations

import os
import subprocess
import sys
import tempfile

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
SRC_DIR = os.path.join(HERE, "bgm_src")
OUT_DIR = os.path.normpath(os.path.join(HERE, "..", "app", "src", "main", "res", "raw"))
SR = 44100

TRACKS = [
    # (원본, 출력, 루프 시작(초), 루프 길이(초), 크로스페이드(초), 목표 음량 RMS(dBFS))
    ("greenhouse_raw.mp3", "bgm_greenhouse.ogg", 1.2, 54.0, 3.0, -21.0),
    ("puzzle_raw.mp3", "bgm_puzzle.ogg", 1.2, 54.0, 3.0, -21.0),
]


def decode(path: str) -> np.ndarray:
    """mp3 → float32 [-1,1] 스테레오 (n, 2) @ 44.1kHz."""
    with tempfile.NamedTemporaryFile(suffix=".f32", delete=False) as tmp:
        tmp_path = tmp.name
    try:
        subprocess.run(
            ["ffmpeg", "-y", "-v", "error", "-i", path,
             "-ac", "2", "-ar", str(SR), "-f", "f32le", tmp_path],
            check=True,
        )
        data = np.fromfile(tmp_path, dtype=np.float32)
    finally:
        os.unlink(tmp_path)
    return data.reshape(-1, 2).astype(np.float64)


def make_loop(x: np.ndarray, start_s: float, length_s: float, fade_s: float) -> np.ndarray:
    start = int(start_s * SR)
    L = int(length_s * SR)
    F = int(fade_s * SR)
    need = L + F
    if start + need > len(x):
        start = max(0, len(x) - need)
    seg = x[start:start + need].copy()
    if len(seg) < need:
        raise ValueError("원본이 루프 길이보다 짧습니다.")
    # 마지막 F 구간을 곡 앞(F)과 eq-power 크로스페이드: 끝이 y[0] 과 이어지도록.
    t = np.linspace(0.0, 1.0, F, endpoint=False)[:, None]
    out_fade = np.cos(t * np.pi / 2.0)
    in_fade = np.sin(t * np.pi / 2.0)
    y = seg[:L].copy()
    y[L - F:L] = seg[L - F:L] * out_fade + seg[0:F] * in_fade
    # 시작 부분을 아주 짧게(5ms) 페이드해서 앞 크로스페이드와 겹치지 않게 하지 않는다 —
    # 크로스페이드가 이미 y[0]≈seg[0] 으로 연속이므로 추가 페이드 없이 그대로 쓴다.
    return y


def normalize_rms(y: np.ndarray, target_db: float) -> np.ndarray:
    rms = float(np.sqrt(np.mean(y ** 2)))
    if rms < 1e-9:
        return y
    gain = 10 ** (target_db / 20.0) / rms
    y = y * gain
    peak = float(np.max(np.abs(y)))
    if peak > 0.89:
        y *= 0.89 / peak
    return y


def encode_ogg(y: np.ndarray, out_path: str) -> None:
    pcm = np.clip(y, -1.0, 1.0).astype(np.float32)
    with tempfile.NamedTemporaryFile(suffix=".f32", delete=False) as tmp:
        tmp_path = tmp.name
    try:
        pcm.tofile(tmp_path)
        subprocess.run(
            ["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ar", str(SR), "-ac", "2",
             "-i", tmp_path, "-c:a", "libvorbis", "-q:a", "3", out_path],
            check=True,
        )
    finally:
        os.unlink(tmp_path)


def main() -> int:
    os.makedirs(OUT_DIR, exist_ok=True)
    for src_name, out_name, start_s, length_s, fade_s, target_db in TRACKS:
        src = os.path.join(SRC_DIR, src_name)
        if not os.path.exists(src):
            print(f"원본이 없습니다: {src}", file=sys.stderr)
            return 1
        x = decode(src)
        y = normalize_rms(make_loop(x, start_s, length_s, fade_s), target_db)
        out = os.path.join(OUT_DIR, out_name)
        encode_ogg(y, out)
        print(f"{out_name}: {length_s:.0f}초 루프, {os.path.getsize(out) / 1024:.0f}KB, 원본 {len(x) / SR:.1f}초")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
