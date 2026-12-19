#!/usr/bin/env python3
"""GLASS TERRA 합성 사운드(SFX) 생성 스크립트 (v2.9 사운드).

외부 음원 없이 numpy 합성 + ffmpeg(Vorbis)으로 `app/src/main/res/raw/*.ogg` 를 만든다.
유리·보석을 만졌을 때의 맑고 경쾌한 소리를 목표로 한다.

    python3 tools/generate_sfx.py

생성 파일 (모두 44.1kHz 모노 Vorbis):
    sfx_select.ogg   타일 선택 (짧은 유리 틱)
    sfx_place.ogg    타일 배치 (보석 '톡' 클링크)
    sfx_ripple.ogg   연쇄 파문 도착 (부드러운 상승 블립)
    sfx_explode.ogg  10개 폭발 (유리 파편 + 낮은 울림) — 250~400ms 대역
    sfx_chain1..4.ogg 연쇄 상승 차임 1~4단계 (펜타토닉: G5 → A5·C6 → C6·D6·E6 → E6·G6·A6·C7)
    sfx_clear.ogg    스테이지 클리어 (펜타토닉 아르페지오 + 온실 화음)
    sfx_fail.ogg     실패 (부드러운 하강 3음)
    sfx_error.ogg    배치 불가 / 오류 (짧은 두 번의 낮은 '툭')
    sfx_star.ogg     별 획득 (반짝임)
"""
from __future__ import annotations

import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

SR = 44100
HERE = os.path.dirname(os.path.abspath(__file__))
OUT_DIR = os.path.normpath(os.path.join(HERE, "..", "app", "src", "main", "res", "raw"))


# ---------------------------------------------------------------------------
# 기본 합성 도우미
# ---------------------------------------------------------------------------
def secs(dur: float) -> int:
    return int(round(dur * SR))


def timeline(n: int) -> np.ndarray:
    return np.arange(n, dtype=np.float64) / SR


def pads(x: np.ndarray, n: int, offset: int = 0) -> np.ndarray:
    """x 를 길이 n 배열의 offset 위치에 더한다(범위 밖은 잘림)."""
    out = np.zeros(n, dtype=np.float64)
    end = min(n, offset + len(x))
    if end > offset:
        out[offset:end] += x[: end - offset]
    return out


def edge_fade(x: np.ndarray, ms: float = 4.0) -> np.ndarray:
    """시작/끝 클릭 방지 페이드."""
    k = max(1, int(SR * ms / 1000.0))
    y = x.copy()
    k = min(k, len(y) // 2) if len(y) > 1 else 0
    if k > 0:
        ramp = np.linspace(0.0, 1.0, k)
        y[:k] *= ramp
        y[-k:] *= ramp[::-1]
    return y


def normalize(x: np.ndarray, peak: float = 0.9) -> np.ndarray:
    m = float(np.max(np.abs(x))) if len(x) else 0.0
    if m < 1e-9:
        return x
    return x * (peak / m)


def bell(freq: float, dur: float, amp: float = 1.0, decay: float = 0.2,
         attack: float = 0.003, bright: float = 1.0) -> np.ndarray:
    """유리/벨 계열 배음 합성음. 배음마다 감쇠 속도가 달라 반짝임이 남는다."""
    n = secs(dur)
    t = timeline(n)
    # (배음 배수, 세기, 감쇠 속도 배수) — 살짝 비정수 배음을 섞어 유리 느낌
    partials = [
        (1.0, 1.00, 1.0),
        (2.0, 0.42 * bright, 1.7),
        (3.01, 0.22 * bright, 2.5),
        (4.18, 0.13 * bright, 3.4),
        (5.43, 0.07 * bright, 4.6),
    ]
    out = np.zeros(n, dtype=np.float64)
    for mult, a, d in partials:
        f = freq * mult
        if f > SR * 0.45:
            continue
        out += a * np.sin(2.0 * np.pi * f * t + 0.13 * mult) * np.exp(-t / (decay / d))
    # 어택 부분의 아주 짧은 유리 클릭
    rng = np.random.default_rng(int(freq * 7) & 0xFFFF)
    click = rng.standard_normal(n) * np.exp(-t / 0.0035) * 0.12 * bright
    env = np.minimum(1.0, t / max(attack, 1e-4))
    return amp * (out + click) * env


def chirp(f0: float, f1: float, dur: float, amp: float = 1.0, decay: float = 0.08,
          attack: float = 0.002, shape: str = "sine") -> np.ndarray:
    """주파수가 f0 → f1 로 지수적으로 변하는 짧은 음."""
    n = secs(dur)
    t = timeline(n)
    if dur <= 0:
        return np.zeros(1)
    k = np.log(max(f1, 1e-6) / max(f0, 1e-6)) / dur
    phase = 2.0 * np.pi * f0 * (np.exp(k * t) - 1.0) / k
    w = np.sin(phase)
    if shape == "soft":
        w = w + 0.28 * np.sin(2.0 * phase) + 0.10 * np.sin(3.0 * phase)
    elif shape == "halt":
        w = w + 0.30 * np.sign(np.sin(phase)) * 0.5
    env = np.minimum(1.0, t / max(attack, 1e-4)) * np.exp(-t / decay)
    return amp * w * env


def noise(dur: float, decay: float, amp: float = 1.0, hp: float = 0.75, rng=None) -> np.ndarray:
    """짧은 노이즈 버스트. hp 가 클수록 밝다(1차 고역 강조)."""
    rng = rng or np.random.default_rng(1234)
    n = secs(dur)
    t = timeline(n)
    w = rng.standard_normal(n)
    if hp > 0:
        lag = np.concatenate([[0.0], w[:-1]])
        w = w - hp * lag
    return amp * w * np.exp(-t / decay)


def mix(n: int, *tracks: np.ndarray) -> np.ndarray:
    out = np.zeros(n, dtype=np.float64)
    for tr in tracks:
        out[: len(tr)] += tr[:n]
    return out


# ---------------------------------------------------------------------------
# 개별 사운드
# ---------------------------------------------------------------------------
def make_select() -> np.ndarray:
    n = secs(0.12)
    x = mix(
        n,
        bell(1760.0, 0.10, amp=0.55, decay=0.028, bright=0.9),
        bell(2637.0, 0.08, amp=0.20, decay=0.020, bright=0.6),
        pads(noise(0.02, 0.004, amp=0.10), n),
    )
    return normalize(edge_fade(x, 3), 0.55)


def make_place() -> np.ndarray:
    n = secs(0.24)
    x = mix(
        n,
        bell(880.0, 0.22, amp=0.55, decay=0.055, bright=1.25),
        bell(1318.5, 0.20, amp=0.34, decay=0.045, bright=1.1),
        bell(1976.0, 0.16, amp=0.18, decay=0.035, bright=0.8),
        pads(chirp(190.0, 140.0, 0.09, amp=0.42, decay=0.03), n),
        pads(noise(0.025, 0.005, amp=0.22, hp=0.85), n),
    )
    return normalize(edge_fade(x, 4), 0.82)


def make_ripple() -> np.ndarray:
    n = secs(0.22)
    x = mix(
        n,
        chirp(720.0, 1180.0, 0.16, amp=0.5, decay=0.055, attack=0.004),
        pads(bell(1568.0, 0.18, amp=0.26, decay=0.05), n, secs(0.05)),
        pads(bell(2349.0, 0.12, amp=0.10, decay=0.035), n, secs(0.06)),
    )
    return normalize(edge_fade(x, 4), 0.62)


def make_explode() -> np.ndarray:
    n = secs(0.46)
    rng = np.random.default_rng(2026)
    # 유리 파편: 밝고 높은 음들이 조금씩 늦게 튀며 짧게 반짝인다
    shards = np.zeros(n, dtype=np.float64)
    for i in range(10):
        f = float(rng.uniform(1750.0, 5300.0))
        delay = int(rng.uniform(0.0, 0.085) * SR)
        dur = float(rng.uniform(0.10, 0.20))
        dec = float(rng.uniform(0.035, 0.065))
        a = float(rng.uniform(0.14, 0.34))
        shards = pads(shards, n, 0) + pads(bell(f, dur, amp=a, decay=dec, bright=0.7), n, delay)
    sparkle = mix(
        n,
        bell(3100.0, 0.14, amp=0.28, decay=0.045, bright=0.9),
        bell(4200.0, 0.12, amp=0.20, decay=0.04, bright=0.7),
        bell(2400.0, 0.16, amp=0.22, decay=0.05, bright=0.9),
    )
    x = mix(
        n,
        noise(0.26, 0.048, amp=0.78, hp=0.78, rng=rng),
        chirp(120.0, 62.0, 0.24, amp=0.85, decay=0.07, attack=0.004),
        sparkle,
        shards,
    )
    return normalize(edge_fade(x, 6), 0.94)


PENTA = {
    "C5": 523.25, "D5": 587.33, "E5": 659.25, "G5": 783.99, "A5": 880.0,
    "C6": 1046.50, "D6": 1174.66, "E6": 1318.51, "G6": 1567.98, "A6": 1760.0,
    "C7": 2093.00,
}


def make_chain(stage: int) -> np.ndarray:
    """연쇄 상승 차임 1~4단계. 단계가 오를수록 음이 올라가고 음 수가 늘어난다."""
    sets = {
        1: ["G5"],
        2: ["A5", "C6"],
        3: ["C6", "D6", "E6"],
        4: ["E6", "G6", "A6", "C7"],
    }
    notes = [PENTA[name] for name in sets[stage]]
    step = 0.062 if stage >= 2 else 0.0
    tail = 0.42
    total = step * (len(notes) - 1) + tail + 0.08
    n = secs(total)
    x = np.zeros(n, dtype=np.float64)
    for i, f in enumerate(notes):
        start = int(i * step * SR)
        a = 0.55 - 0.04 * i
        x += pads(bell(f, tail, amp=a, decay=0.20, bright=1.1), n, start)
        # 옥타브 위 은은한 반짝임
        x += pads(bell(f * 2.0, tail * 0.7, amp=a * 0.22, decay=0.12, bright=0.6), n, start + secs(0.02))
    # 은은한 상승 공기감
    x += pads(chirp(900.0 + stage * 180.0, 1400.0 + stage * 220.0, 0.22, amp=0.10, decay=0.12, shape="sine"), n, secs(0.02))
    return normalize(edge_fade(x, 5), 0.74)


def make_clear() -> np.ndarray:
    total = 1.65
    n = secs(total)
    arp = [523.25, 587.33, 659.25, 783.99, 880.0, 1046.50, 1318.51, 1567.98, 2093.00]
    x = np.zeros(n, dtype=np.float64)
    for i, f in enumerate(arp):
        start = secs(0.075 * i)
        x += pads(bell(f, 0.62, amp=0.46 - 0.02 * i, decay=0.26, bright=1.05), n, start)
        x += pads(bell(f * 2.0, 0.3, amp=0.10, decay=0.14, bright=0.6), n, start + secs(0.02))
    # 온실 화음 (C add9 계열 펜타토닉)
    pad = np.zeros(n, dtype=np.float64)
    t = timeline(n)
    for f, a in [(261.63, 0.16), (392.0, 0.10), (523.25, 0.09), (659.25, 0.07), (783.99, 0.05)]:
        pad += a * np.sin(2.0 * np.pi * f * t + 0.2) * (1.0 + 0.12 * np.sin(2.0 * np.pi * 4.5 * t))
    pad_env = np.minimum(1.0, t / 0.18) * np.exp(-t / 1.15)
    x += pad * pad_env
    # 반짝이는 빛 입자
    rng = np.random.default_rng(77)
    for i in range(12):
        f = float(rng.choice([1567.98, 2093.0, 2637.0, 3136.0, 3520.0]))
        start = secs(0.42 + rng.uniform(0.0, 0.6))
        x += pads(bell(f, 0.25, amp=0.12, decay=0.06, bright=0.6), n, start)
    return normalize(edge_fade(x, 12), 0.90)


def make_fail() -> np.ndarray:
    total = 0.95
    n = secs(total)
    x = np.zeros(n, dtype=np.float64)
    seq = [(440.0, 0.0), (349.23, 0.16), (293.66, 0.32)]
    for f, st in seq:
        b = chirp(f * 1.015, f * 0.985, 0.5, amp=0.40, decay=0.22, attack=0.012, shape="soft")
        x += pads(b, n, secs(st))
        x += pads(bell(f, 0.4, amp=0.12, decay=0.14, bright=0.4), n, secs(st))
    t = timeline(n)
    x += 0.10 * np.sin(2.0 * np.pi * 110.0 * t) * np.minimum(1.0, t / 0.05) * np.exp(-t / 0.5)
    return normalize(edge_fade(x, 12), 0.62)


def make_error() -> np.ndarray:
    n = secs(0.24)
    x = mix(
        n,
        chirp(233.0, 196.0, 0.085, amp=0.5, decay=0.045, attack=0.004, shape="soft"),
        pads(chirp(185.0, 150.0, 0.09, amp=0.45, decay=0.05, attack=0.004, shape="soft"), n, secs(0.085)),
        pads(noise(0.02, 0.006, amp=0.08, hp=0.4), n),
    )
    return normalize(edge_fade(x, 5), 0.58)


def make_star() -> np.ndarray:
    n = secs(0.38)
    x = np.zeros(n, dtype=np.float64)
    for i, f in enumerate([1567.98, 2093.0, 2637.0, 3136.0]):
        x += pads(bell(f, 0.30, amp=0.42 - 0.06 * i, decay=0.075, bright=1.0), n, secs(0.032 * i))
    return normalize(edge_fade(x, 5), 0.70)


# ---------------------------------------------------------------------------
# WAV 저장 + Ogg Vorbis 변환
# ---------------------------------------------------------------------------
def write_wav(path: str, x: np.ndarray) -> None:
    pcm = np.clip(x, -1.0, 1.0)
    data = (pcm * 32767.0).astype("<i2").tobytes()
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data)


def encode_ogg(wav_path: str, ogg_path: str) -> None:
    cmd = [
        "ffmpeg", "-y", "-loglevel", "error", "-i", wav_path,
        "-c:a", "libvorbis", "-q:a", "5", "-ar", str(SR), "-ac", "1",
        "-map_metadata", "-1", ogg_path,
    ]
    subprocess.run(cmd, check=True)


def main() -> int:
    os.makedirs(OUT_DIR, exist_ok=True)
    sounds = {
        "sfx_select": make_select(),
        "sfx_place": make_place(),
        "sfx_ripple": make_ripple(),
        "sfx_explode": make_explode(),
        "sfx_chain1": make_chain(1),
        "sfx_chain2": make_chain(2),
        "sfx_chain3": make_chain(3),
        "sfx_chain4": make_chain(4),
        "sfx_clear": make_clear(),
        "sfx_fail": make_fail(),
        "sfx_error": make_error(),
        "sfx_star": make_star(),
    }
    with tempfile.TemporaryDirectory() as tmp:
        for name, data in sounds.items():
            wav = os.path.join(tmp, name + ".wav")
            ogg = os.path.join(OUT_DIR, name + ".ogg")
            write_wav(wav, data)
            encode_ogg(wav, ogg)
            size = os.path.getsize(ogg)
            print(f"{name}.ogg  {len(data) / SR * 1000:6.0f} ms  {size:6d} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
