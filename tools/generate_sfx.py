#!/usr/bin/env python3
"""GLASS TERRA 합성 사운드(SFX) 생성 스크립트 (v2.9 사운드, Phase 2 확장) — 이전 버전 기록용.

※ 현재 `app/src/main/res/raw/sfx_*.ogg` 24종은 유리 ASMR 효과음 키트 HTML 을 렌더링하는
   `tools/render_kit_sfx.py` 결과물이다. 이 스크립트를 실행하면 이전 합성음으로 덮어쓴다.

외부 음원 없이 numpy 합성 + ffmpeg(Vorbis)으로 `app/src/main/res/raw/sfx_*.ogg` 를 만든다.
유리·보석을 만졌을 때의 맑고 경쾌한 소리를 목표로 한다. Phase 2에서 모든 SFX를
**스테레오 + 짧은 온실 리버브(꼬리)**로 감싸 공간감·울림을 살렸고, v2.7~2.9의
프리즘·태양꽃·봉인 유리·물방울·식물 성장·개화 효과음을 추가했다.

    python3 tools/generate_sfx.py

생성 파일 (모두 44.1kHz 스테레오 Vorbis):
    sfx_select.ogg     타일 선택 (짧은 유리 틱)
    sfx_place.ogg      타일 배치 (보석 '톡' 클링크)
    sfx_ripple.ogg     연쇄 파문 도착 (부드러운 상승 블립)
    sfx_explode.ogg    10개 폭발 (유리 파편 + 낮은 울림 + 리버브 꼬리)
    sfx_chain1..4.ogg  연쇄 상승 차임 1~4단계 (펜타토닉: G5 → A5·C6 → C6·D6·E6 → E6·G6·A6·C7)
    sfx_clear.ogg      스테이지 클리어 (펜타토닉 아르페지오 + 온실 화음)
    sfx_fail.ogg       실패 (부드러운 하강 3음)
    sfx_error.ogg      배치 불가 / 오류 (짧은 두 번의 낮은 '툭')
    sfx_star.ogg       별 획득 (반짝임)
    sfx_prism.ogg      프리즘 타일 발동 — 무지갯빛 상승 마법 차임 (v2.9 §5.1)
    sfx_sunflower.ogg  태양꽃 발동 — 따뜻한 종소리 + 꽃잎 펼침 (v2.9 §5.2)
    sfx_seal_crack.ogg 봉인된 유리 첫 폭발 — 표면 균열 (v2.9 §6)
    sfx_seal_break.ogg 봉인 해제 — 균열 + 유리 조각이 빛으로 흩어지는 해방음 (v2.9 §6)
    sfx_droplet.ogg    물방울 획득 — 맑은 물방울 소리 (v2.9 §9.2)
    sfx_grow.ogg       식물 성장 — 잎이 자라는 바스락 + 상승 셀레스타 (v2.9 §7)
    sfx_bloom.ogg      식물 개화 — 개화 전용 화음·반짝임 강조 (v2.9 §7.4, §9.2)
    sfx_scissors.ogg   가지치기 가위 — 두 번의 스닙과 유리 스택이 사라지는 소리 (Phase 3)
    sfx_refresh.ogg    트레이 새로고침 — 카드 섞는 바람 + 새 타일 3장 차임 (Phase 3)
    sfx_chime.ogg      온실 식물 탭 — 유리 차임 두 음 (Phase 4)
    sfx_achieve.ogg    업적 달성 — 밝은 상승 아르페지오 + 반짝임 (Phase 4)
    sfx_revive.ogg     실패 이어하기 — 물방울이 차오르며 다시 피어나는 차임 (Phase 4)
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
# 스테레오 · 리버브 (Phase 2: 입체감과 온실 울림)
# ---------------------------------------------------------------------------
def fft_convolve(a: np.ndarray, b: np.ndarray) -> np.ndarray:
    n = len(a) + len(b) - 1
    nfft = 1 << (n - 1).bit_length()
    A = np.fft.rfft(a, nfft)
    B = np.fft.rfft(b, nfft)
    return np.fft.irfft(A * B, nfft)[:n]


def make_ir(dur: float, decay: float, seed: int, brightness: float = 0.5) -> np.ndarray:
    """온실 유리벽에 반사되는 짧은 리버브 임펄스 응답(초기 반사 + 지수 감쇠 잔향)."""
    rng = np.random.default_rng(seed)
    n = secs(dur)
    t = timeline(n)
    w = rng.standard_normal(n)
    k = 5
    sm = np.convolve(w, np.ones(k) / k, mode="same")
    ir = (brightness * w + (1.0 - brightness) * sm) * np.exp(-t / decay)
    ir[0] = 1.0
    for d, a in [(0.011, 0.45), (0.019, 0.32), (0.031, 0.24), (0.047, 0.16)]:
        idx = int(d * SR)
        if idx < n:
            ir[idx] += a
    # 저역을 조금 눌러 따뜻한 울림으로
    ir = np.convolve(ir, np.ones(3) / 3.0, mode="same")
    return ir / max(1e-9, float(np.sqrt(np.sum(ir ** 2))))


_IR_CACHE: dict[tuple, np.ndarray] = {}


def room_ir(channel: int, room: float, bright: float) -> np.ndarray:
    key = (channel, round(room, 3), round(bright, 3))
    if key not in _IR_CACHE:
        _IR_CACHE[key] = make_ir(room + 0.25, room / 3.2, 100 + channel * 37, bright)
    return _IR_CACHE[key]


def to_stereo(x: np.ndarray, wet: float = 0.20, room: float = 0.42, bright: float = 0.48,
              tail: float = 0.22, peak: float = 0.9) -> np.ndarray:
    """모노 신호에 좌우가 살짝 다른 온실 리버브를 입혀 스테레오로 만든다."""
    n = len(x) + secs(tail)
    dry = np.zeros(n, dtype=np.float64)
    dry[: len(x)] = x
    wl = fft_convolve(x, room_ir(0, room, bright))[:n]
    wr = fft_convolve(x, room_ir(1, room, bright))[:n]
    y = np.stack([dry + wet * wl, dry + wet * wr], axis=1)
    m = float(np.max(np.abs(y)))
    if m > 1e-9:
        y = y * (peak / m)
    k = min(secs(0.025), n // 2)
    if k > 0:
        ramp = np.linspace(1.0, 0.0, k)[:, None]
        y[-k:] *= ramp
    # 아주 짧은 시작 페이드(클릭 방지)
    k0 = min(secs(0.002), n // 2)
    if k0 > 0:
        y[:k0] *= np.linspace(0.0, 1.0, k0)[:, None]
    return y


# ---------------------------------------------------------------------------
# 개별 사운드 (모노 드라이 신호 → main 에서 to_stereo 로 감싼다)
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


def make_prism() -> np.ndarray:
    """프리즘 타일: 무지갯빛 상승 마법 차임 (C6 → E6 → G6 → B6 → D7 → F#7)."""
    notes = [1046.50, 1318.51, 1567.98, 1975.53, 2349.32, 2959.96]
    total = 0.72
    n = secs(total)
    x = np.zeros(n, dtype=np.float64)
    for i, f in enumerate(notes):
        start = secs(0.045 * i)
        x += pads(bell(f, 0.42, amp=0.42 - 0.03 * i, decay=0.16, bright=1.2), n, start)
        x += pads(bell(f * 2.0, 0.24, amp=0.10, decay=0.08, bright=0.7), n, start + secs(0.015))
    # 무지갯빛 공기 스윕
    x += pads(chirp(1800.0, 5200.0, 0.36, amp=0.08, decay=0.16, attack=0.05), n, secs(0.04))
    rng = np.random.default_rng(505)
    for i in range(6):
        f = float(rng.choice([2637.0, 3136.0, 3951.0, 4698.0]))
        x += pads(bell(f, 0.18, amp=0.08, decay=0.05, bright=0.8), n, secs(0.2 + rng.uniform(0.0, 0.3)))
    return normalize(edge_fade(x, 5), 0.72)


def make_sunflower() -> np.ndarray:
    """태양꽃 발동: 따뜻한 종소리 화음과 꽃잎이 펴지는 숨결."""
    total = 0.86
    n = secs(total)
    x = np.zeros(n, dtype=np.float64)
    for i, (f, a) in enumerate([(392.0, 0.42), (587.33, 0.34), (783.99, 0.30), (1174.66, 0.18)]):
        start = secs(0.028 * i)
        x += pads(bell(f, 0.78, amp=a, decay=0.30, attack=0.006, bright=0.95), n, start)
        x += pads(bell(f * 2.0, 0.4, amp=a * 0.20, decay=0.14, bright=0.6), n, start + secs(0.02))
    t = timeline(n)
    # 따뜻한 중심 빛 (부드러운 사인 패드 + 비브라토)
    x += 0.16 * np.sin(2.0 * np.pi * 196.0 * t) * (1.0 + 0.08 * np.sin(2.0 * np.pi * 5.0 * t)) * np.minimum(1.0, t / 0.05) * np.exp(-t / 0.42)
    x += pads(noise(0.28, 0.09, amp=0.07, hp=0.55), n, secs(0.03))
    rng = np.random.default_rng(606)
    for i in range(5):
        f = float(rng.choice([1567.98, 1975.53, 2349.32]))
        x += pads(bell(f, 0.2, amp=0.07, decay=0.06, bright=0.7), n, secs(0.22 + rng.uniform(0.0, 0.25)))
    return normalize(edge_fade(x, 6), 0.80)


def make_seal_crack() -> np.ndarray:
    """봉인된 유리 첫 폭발: 짧은 균열과 유리 긁힘."""
    total = 0.34
    n = secs(total)
    rng = np.random.default_rng(707)
    x = np.zeros(n, dtype=np.float64)
    # 날카로운 균열 3연타
    for i, d in enumerate([0.0, 0.045, 0.085]):
        x += pads(noise(0.05, 0.008 + 0.003 * i, amp=0.55 - 0.1 * i, hp=0.9, rng=rng), n, secs(d))
    # 유리 결정이 긁히는 비정수 배음
    for f, d, a in [(2350.0, 0.0, 0.30), (3120.0, 0.04, 0.22), (4180.0, 0.09, 0.16)]:
        cn = secs(0.22)
        chip = mix(
            cn,
            bell(f, 0.22, amp=a, decay=0.05, bright=0.9),
            pads(bell(f * 1.47, 0.16, amp=a * 0.5, decay=0.035, bright=0.6), cn),
        )
        x += pads(chip, n, secs(d))
    x += pads(chirp(260.0, 180.0, 0.08, amp=0.30, decay=0.03), n)
    return normalize(edge_fade(x, 4), 0.74)


def make_seal_break() -> np.ndarray:
    """봉인 해제: 균열이 깨지고 유리 조각이 빛으로 흩어지며 풀리는 해방음."""
    total = 0.85
    n = secs(total)
    rng = np.random.default_rng(808)
    x = np.zeros(n, dtype=np.float64)
    for i, d in enumerate([0.0, 0.035, 0.07]):
        x += pads(noise(0.06, 0.01, amp=0.5 - 0.08 * i, hp=0.88, rng=rng), n, secs(d))
    # 흩어지는 유리 파편 상승
    for i, f in enumerate([1318.51, 1567.98, 1975.53, 2349.32, 2637.02, 3135.96]):
        start = secs(0.05 + 0.042 * i)
        x += pads(bell(f, 0.46, amp=0.34 - 0.03 * i, decay=0.17, bright=1.1), n, start)
    # 해방되는 공기 흐름 (상승 스윕 + 부드러운 패드)
    x += pads(chirp(520.0, 1760.0, 0.42, amp=0.14, decay=0.24, attack=0.04), n, secs(0.04))
    t = timeline(n)
    pad = (np.sin(2.0 * np.pi * 392.0 * t) + 0.6 * np.sin(2.0 * np.pi * 587.33 * t)) * np.minimum(1.0, t / 0.12) * np.exp(-t / 0.36)
    x += 0.10 * pad
    for i in range(8):
        f = float(rng.choice([2637.0, 3136.0, 3951.0, 4698.0]))
        x += pads(bell(f, 0.2, amp=0.08, decay=0.055, bright=0.8), n, secs(0.25 + rng.uniform(0.0, 0.4)))
    return normalize(edge_fade(x, 6), 0.84)


def make_droplet() -> np.ndarray:
    """물방울 획득: 맑은 물방울이 떨어져 톡 퍼지는 소리."""
    total = 0.24
    n = secs(total)
    x = np.zeros(n, dtype=np.float64)
    drop = chirp(620.0, 1320.0, 0.11, amp=0.55, decay=0.035, attack=0.002, shape="sine")
    x += pads(drop, n)
    x += pads(bell(1975.53, 0.16, amp=0.16, decay=0.055, bright=0.8), n, secs(0.035))
    x += pads(noise(0.03, 0.008, amp=0.08, hp=0.7), n, secs(0.04))
    return normalize(edge_fade(x, 4), 0.62)


def make_grow() -> np.ndarray:
    """식물 성장: 잎이 자라는 바스락거림과 부드러운 상승 셀레스타."""
    total = 0.72
    n = secs(total)
    rng = np.random.default_rng(909)
    t = timeline(n)
    rustle = noise(0.5, 0.22, amp=0.30, hp=0.45, rng=rng)
    swell = np.minimum(1.0, t[: len(rustle)] / 0.12) * (0.75 + 0.25 * np.sin(2.0 * np.pi * 9.0 * t[: len(rustle)]))
    x = pads(rustle * swell, n)
    for i, (f, st) in enumerate([(523.25, 0.05), (659.25, 0.16), (783.99, 0.27), (1046.50, 0.38)]):
        x += pads(bell(f, 0.34, amp=0.30 - 0.04 * i, decay=0.13, attack=0.008, bright=0.9), n, secs(st))
    x += pads(chirp(300.0, 520.0, 0.34, amp=0.08, decay=0.2, attack=0.08, shape="soft"), n, secs(0.06))
    return normalize(edge_fade(x, 6), 0.66)


def make_bloom() -> np.ndarray:
    """식물 개화: 꽃잎이 열리며 터지는 개화 전용 아르페지오와 따뜻한 화음."""
    total = 1.35
    n = secs(total)
    arp = [523.25, 659.25, 783.99, 1046.50, 1318.51, 1567.98, 2093.00, 2637.02]
    x = np.zeros(n, dtype=np.float64)
    for i, f in enumerate(arp):
        start = secs(0.07 * i)
        x += pads(bell(f, 0.75, amp=0.40 - 0.025 * i, decay=0.28, attack=0.004, bright=1.1), n, start)
        x += pads(bell(f * 2.0, 0.35, amp=0.10, decay=0.14, bright=0.6), n, start + secs(0.02))
    t = timeline(n)
    pad = (
        0.15 * np.sin(2.0 * np.pi * 261.63 * t)
        + 0.11 * np.sin(2.0 * np.pi * 392.0 * t + 0.3)
        + 0.08 * np.sin(2.0 * np.pi * 523.25 * t + 0.6)
        + 0.05 * np.sin(2.0 * np.pi * 659.25 * t + 0.9)
    ) * np.minimum(1.0, t / 0.16) * np.exp(-t / 0.85)
    x += pad
    rng = np.random.default_rng(1010)
    for i in range(14):
        f = float(rng.choice([1567.98, 2093.0, 2637.02, 3135.96, 3951.07]))
        x += pads(bell(f, 0.26, amp=0.09, decay=0.065, bright=0.7), n, secs(0.35 + rng.uniform(0.0, 0.65)))
    x += pads(noise(0.4, 0.14, amp=0.06, hp=0.6), n, secs(0.02))
    return normalize(edge_fade(x, 10), 0.88)


def make_scissors() -> np.ndarray:
    """가지치기 가위(Phase 3): 가위날이 '싹싹' 맞물리는 두 번의 스닙과 유리 스택이 사라지는 소리."""
    total = 0.46
    n = secs(total)
    rng = np.random.default_rng(1212)
    x = np.zeros(n, dtype=np.float64)
    # 두 번의 날 맞물림 (짧은 고역 노이즈 + 금속 링)
    for st, amp, f in [(0.0, 1.0, 2793.83), (0.085, 0.85, 3322.44)]:
        x += pads(noise(0.045, 0.006, amp=0.50 * amp, hp=0.95, rng=rng), n, secs(st))
        x += pads(bell(f, 0.16, amp=0.26 * amp, decay=0.035, bright=0.9), n, secs(st + 0.006))
        x += pads(chirp(f * 0.7, f * 1.35, 0.07, amp=0.12 * amp, decay=0.02), n, secs(st))
    # 유리 스택이 가볍게 흩어지는 소리
    for i, f in enumerate([1318.51, 1567.98, 2093.0, 2637.02]):
        x += pads(bell(f, 0.24, amp=0.16 - 0.02 * i, decay=0.075, bright=0.8), n, secs(0.12 + 0.022 * i))
    x += pads(noise(0.22, 0.07, amp=0.10, hp=0.7, rng=rng), n, secs(0.10))
    x += pads(chirp(880.0, 420.0, 0.12, amp=0.10, decay=0.05), n, secs(0.13))
    return normalize(edge_fade(x, 5), 0.78)


def make_refresh() -> np.ndarray:
    """트레이 새로고침(Phase 3): 카드를 섞는 바람 소리와 새 타일 3장이 톡톡톡 올라오는 차임."""
    total = 0.66
    n = secs(total)
    rng = np.random.default_rng(1313)
    x = np.zeros(n, dtype=np.float64)
    # 섞이는 바람
    x += pads(noise(0.34, 0.12, amp=0.26, hp=0.45, rng=rng), n, secs(0.0))
    x += pads(chirp(420.0, 1180.0, 0.30, amp=0.12, decay=0.16, attack=0.04, shape="soft"), n, secs(0.02))
    x += pads(chirp(900.0, 520.0, 0.18, amp=0.07, decay=0.10, attack=0.03), n, secs(0.14))
    # 새 타일 3장 (E6 → G6 → C7)
    for i, f in enumerate([1318.51, 1567.98, 2093.0]):
        st = 0.22 + 0.07 * i
        x += pads(bell(f, 0.30, amp=0.34 - 0.03 * i, decay=0.11, attack=0.004, bright=1.0), n, secs(st))
        x += pads(bell(f * 2.0, 0.18, amp=0.09, decay=0.06, bright=0.6), n, secs(st + 0.012))
    rng2 = np.random.default_rng(1314)
    for i in range(5):
        f = float(rng2.choice([2093.0, 2637.02, 3135.96]))
        x += pads(bell(f, 0.18, amp=0.07, decay=0.05, bright=0.7), n, secs(0.42 + rng2.uniform(0.0, 0.14)))
    return normalize(edge_fade(x, 6), 0.78)


def make_chime() -> np.ndarray:
    """온실 식물 탭(Phase 4): 맑고 부드러운 유리 차임 두 음(E6 → B6)과 짧은 반짝임."""
    total = 0.62
    n = secs(total)
    x = np.zeros(n, dtype=np.float64)
    x += pads(bell(1318.51, 0.46, amp=0.46, decay=0.16, attack=0.004, bright=0.9), n, secs(0.0))
    x += pads(bell(1975.53, 0.40, amp=0.34, decay=0.14, attack=0.004, bright=0.95), n, secs(0.085))
    x += pads(bell(2637.02, 0.30, amp=0.16, decay=0.10, attack=0.003, bright=0.8), n, secs(0.15))
    rng = np.random.default_rng(1401)
    for i in range(4):
        f = float(rng.choice([1975.53, 2637.02, 3135.96]))
        x += pads(bell(f, 0.22, amp=0.08, decay=0.07, bright=0.7), n, secs(0.18 + rng.uniform(0.0, 0.18)))
    return normalize(edge_fade(x, 5), 0.72)


def make_achieve() -> np.ndarray:
    """업적 달성(Phase 4): 밝은 상승 아르페지오(C6 → E6 → G6 → C7) + 별가루 반짝임."""
    total = 0.95
    n = secs(total)
    x = np.zeros(n, dtype=np.float64)
    notes = [1046.5, 1318.51, 1567.98, 2093.0]
    for i, f in enumerate(notes):
        st = 0.06 * i
        x += pads(bell(f, 0.55, amp=0.42 - 0.03 * i, decay=0.18, attack=0.004, bright=1.05), n, secs(st))
        x += pads(bell(f * 0.5, 0.34, amp=0.15, decay=0.12, bright=0.7), n, secs(st))
    # 마지막 화음 (C7 + E7 + G6)
    for f, a in [(2093.0, 0.30), (2637.02, 0.18), (1567.98, 0.16)]:
        x += pads(bell(f, 0.55, amp=a, decay=0.20, attack=0.004, bright=1.0), n, secs(0.26))
    rng = np.random.default_rng(1402)
    for i in range(8):
        f = float(rng.choice([2093.0, 2637.02, 3135.96, 4186.0]))
        x += pads(bell(f, 0.20, amp=0.07, decay=0.06, bright=0.75), n, secs(0.42 + rng.uniform(0.0, 0.34)))
    return normalize(edge_fade(x, 6), 0.82)


def make_revive() -> np.ndarray:
    """실패 이어하기(Phase 4): 물방울 소리 + 다시 차오르는 온기 어린 상승 차임(A5 → E6)."""
    total = 0.78
    n = secs(total)
    x = np.zeros(n, dtype=np.float64)
    x += pads(chirp(520.0, 1380.0, 0.26, amp=0.24, decay=0.12, attack=0.010, shape="soft"), n, secs(0.0))
    x += pads(bell(880.0, 0.46, amp=0.36, decay=0.16, attack=0.004, bright=0.9), n, secs(0.10))
    x += pads(bell(1318.51, 0.44, amp=0.32, decay=0.16, attack=0.004, bright=0.95), n, secs(0.22))
    x += pads(bell(1760.0, 0.36, amp=0.18, decay=0.13, attack=0.004, bright=0.85), n, secs(0.34))
    rng = np.random.default_rng(1403)
    for i in range(4):
        x += pads(bell(float(rng.choice([1760.0, 2093.0, 2637.02])), 0.18, amp=0.07, decay=0.06, bright=0.7), n, secs(0.36 + rng.uniform(0.0, 0.20)))
    return normalize(edge_fade(x, 6), 0.78)


# ---------------------------------------------------------------------------
# WAV 저장 + Ogg Vorbis 변환
# ---------------------------------------------------------------------------
def write_wav(path: str, x: np.ndarray) -> None:
    """x 가 1차원(모노)이면 모노로, (n, 2)면 스테레오로 16bit WAV 를 쓴다."""
    wav = np.clip(x, -1.0, 1.0)
    channels = 1 if wav.ndim == 1 else wav.shape[1]
    data = (wav * 32767.0).astype("<i2").tobytes()
    with wave.open(path, "wb") as w:
        w.setnchannels(channels)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data)


def encode_ogg(wav_path: str, ogg_path: str, channels: int = 2) -> None:
    cmd = [
        "ffmpeg", "-y", "-loglevel", "error", "-i", wav_path,
        "-c:a", "libvorbis", "-q:a", "4", "-ar", str(SR), "-ac", str(channels),
        "-map_metadata", "-1", ogg_path,
    ]
    subprocess.run(cmd, check=True)


def main() -> int:
    os.makedirs(OUT_DIR, exist_ok=True)
    # (이름, 모노 드라이 신호, 리버브 설정 wet/room/bright/tail)
    dry = {
        "sfx_select": (make_select(), 0.14, 0.28, 0.44, 0.10),
        "sfx_place": (make_place(), 0.20, 0.40, 0.50, 0.18),
        "sfx_ripple": (make_ripple(), 0.18, 0.36, 0.52, 0.16),
        "sfx_explode": (make_explode(), 0.24, 0.48, 0.46, 0.26),
        "sfx_chain1": (make_chain(1), 0.22, 0.44, 0.52, 0.22),
        "sfx_chain2": (make_chain(2), 0.24, 0.46, 0.52, 0.26),
        "sfx_chain3": (make_chain(3), 0.26, 0.50, 0.54, 0.30),
        "sfx_chain4": (make_chain(4), 0.28, 0.54, 0.56, 0.34),
        "sfx_clear": (make_clear(), 0.26, 0.56, 0.50, 0.30),
        "sfx_fail": (make_fail(), 0.20, 0.40, 0.40, 0.20),
        "sfx_error": (make_error(), 0.10, 0.24, 0.36, 0.08),
        "sfx_star": (make_star(), 0.22, 0.42, 0.56, 0.22),
        "sfx_prism": (make_prism(), 0.28, 0.52, 0.58, 0.34),
        "sfx_sunflower": (make_sunflower(), 0.26, 0.52, 0.52, 0.36),
        "sfx_seal_crack": (make_seal_crack(), 0.18, 0.34, 0.52, 0.18),
        "sfx_seal_break": (make_seal_break(), 0.28, 0.54, 0.54, 0.36),
        "sfx_droplet": (make_droplet(), 0.16, 0.30, 0.52, 0.12),
        "sfx_grow": (make_grow(), 0.22, 0.44, 0.46, 0.24),
        "sfx_bloom": (make_bloom(), 0.28, 0.58, 0.52, 0.36),
        "sfx_scissors": (make_scissors(), 0.20, 0.38, 0.52, 0.18),
        "sfx_refresh": (make_refresh(), 0.24, 0.46, 0.54, 0.24),
        "sfx_chime": (make_chime(), 0.24, 0.48, 0.56, 0.26),
        "sfx_achieve": (make_achieve(), 0.28, 0.58, 0.56, 0.36),
        "sfx_revive": (make_revive(), 0.24, 0.50, 0.52, 0.28),
    }
    with tempfile.TemporaryDirectory() as tmp:
        for name, (mono, wet, room, bright, tail) in dry.items():
            data = to_stereo(mono, wet=wet, room=room, bright=bright, tail=tail)
            wav = os.path.join(tmp, name + ".wav")
            ogg = os.path.join(OUT_DIR, name + ".ogg")
            write_wav(wav, data)
            encode_ogg(wav, ogg, channels=2)
            size = os.path.getsize(ogg)
            print(f"{name}.ogg  {len(data) / SR * 1000:6.0f} ms  {size:6d} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
