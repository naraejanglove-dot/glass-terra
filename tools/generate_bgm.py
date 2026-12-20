#!/usr/bin/env python3
"""GLASS TERRA 앰비언트 BGM 루프 생성 스크립트 (v2.10 §7 · Phase 7).

`tools/bgm_src/` 의 원본 4곡을 읽어 이음매가 자연스러운 **무한 반복용 OGG Vorbis** 네 곡을 만든다.

    python3 tools/generate_bgm.py

- `bgm_greenhouse.ogg` — 메뉴·스테이지 선택·햇살 온실·도감 앰비언트 (petals_under_glass.mp3)
- `bgm_autumn.ogg`     — 가을 온실 BGM (terracotta_afternoon.mp3)
- `bgm_moon.ogg`       — 달빛·겨울 온실 BGM (glasshouse_moon.mp3)
- `bgm_puzzle.ogg`     — 퍼즐 플레이(스테이지·일일 도전) 전용 (puzzle_bgm_01.wav)

루프 이음새: 원본의 [시작 offset, 시작+L+F] 구간에서 몸통 L초 바로 뒤의 꼬리 F초를 루프 **앞 F초에**
동일 파워(eq-power)로 겹쳐 크로스페이드한다(테일은 서서히 사라지고 헤드는 서서히 차오른다).
출력 길이는 L초이며, 끝(몸통의 마지막, 원본 시간 시작+L-ε) → 처음(테일이 그대로 이어지며 사라지고 헤드가 차오름)이
원본의 연속된 흐름 그대로 매끄럽게 이어진다. 원본의 페이드아웃이 시작되기 전 음악이 살아 있는 지점에서 꼬리를 잡는다.
모든 곡은 RMS -21 dBFS 수준으로 정규화하고 피크가 0.89(-1 dBFS)를 넘지 않게 제한한다. 출력은 44.1kHz 스테레오 OGG(q3).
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
    # (원본, 출력, 루프 시작(초), 루프 몸통 길이 L(초), 크로스페이드 테일 F(초), 목표 음량 RMS(dBFS))
    # 테일은 [시작+L, 시작+L+F] 구간 — 원본 페이드아웃이 시작되기 전의 살아 있는 소리.
    ("petals_under_glass.mp3", "bgm_greenhouse.ogg", 0.0, 169.0, 3.0, -21.0),
    ("terracotta_afternoon.mp3", "bgm_autumn.ogg", 0.0, 167.5, 3.0, -21.0),
    ("glasshouse_moon.mp3", "bgm_moon.ogg", 0.0, 168.5, 3.0, -21.0),
    ("puzzle_bgm_01.wav", "bgm_puzzle.ogg", 0.8, 38.5, 2.4, -21.0),
]


def decode(path: str) -> np.ndarray:
    """원본 → float32 [-1,1] 스테레오 (n, 2) @ 44.1kHz."""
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
    """[시작, 시작+L+F] 구간에서 몸통 L초 바로 뒤의 꼬리 F초를 루프 앞 F초에 겹쳐 크로스페이드한다.

    y[0:F] = seg[0:F]*fade_in + seg[L:L+F]*fade_out,  y[F:L] = seg[F:L].
    끝 y[L-1]=seg[L-1] → 처음 y[0]=seg[L] 로 원본의 시간 흐름이 그대로 이어지고,
    꼬리는 루프 앞부분에서 서서히 사라지며 헤드가 차오른다.
    """
    start = int(start_s * SR)
    L = int(length_s * SR)
    F = int(fade_s * SR)
    need = L + F
    if start + need > len(x):
        start = max(0, len(x) - need)
    seg = x[start:start + need].copy()
    if len(seg) < need:
        raise ValueError("원본이 루프 길이보다 짧습니다.")
    t = np.linspace(0.0, 1.0, F, endpoint=False)[:, None]
    fade_out = np.cos(t * np.pi / 2.0)  # 꼬리(테일)가 서서히 사라짐
    fade_in = np.sin(t * np.pi / 2.0)   # 곡 머리(헤드)가 서서히 차오름
    y = seg[:L].copy()
    y[:F] = seg[:F] * fade_in + seg[L:L + F] * fade_out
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


def seam_report(y: np.ndarray) -> str:
    """루프 이음새(y[-1] → y[0])의 점프가 곡 안의 보통 샘플 간 변화량과 비슷한지 확인."""
    step = np.abs(np.diff(y[:, 0]))
    jump = float(np.abs(y[0, 0] - y[-1, 0]))
    typical = float(np.percentile(step, 99))
    rms = lambda a: 20 * np.log10(float(np.sqrt(np.mean(a ** 2))) + 1e-12)
    n = int(0.2 * SR)
    return (
        f"seam jump {jump:.5f} (step p99 {typical:.5f}), "
        f"head200ms {rms(y[:n]):.1f} dBFS · tail200ms {rms(y[-n:]):.1f} dBFS"
    )


def main() -> int:
    os.makedirs(OUT_DIR, exist_ok=True)
    for src_name, out_name, start_s, length_s, fade_s, target_db in TRACKS:
        src = os.path.join(SRC_DIR, src_name)
        if not os.path.exists(src):
            print(f"원본이 없습니다: {src}", file=sys.stderr)
            return 1
        x = decode(src)
        loop = make_loop(x, start_s, length_s, fade_s)
        y = normalize_rms(loop, target_db)
        out = os.path.join(OUT_DIR, out_name)
        encode_ogg(y, out)
        rms_db = 20 * np.log10(float(np.sqrt(np.mean(y ** 2))) + 1e-12)
        peak_db = 20 * np.log10(float(np.max(np.abs(y))) + 1e-12)
        print(
            f"{out_name}: {length_s:.1f}초 루프({fade_s:.1f}초 크로스페이드), "
            f"{os.path.getsize(out) / 1024:.0f}KB, RMS {rms_db:.1f} dBFS · peak {peak_db:.1f} dBFS, "
            f"원본 {len(x) / SR:.1f}초 · {seam_report(y)}"
        )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
