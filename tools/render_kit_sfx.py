#!/usr/bin/env python3
"""GLASS TERRA 유리 ASMR 효과음 키트(HTML) → app/src/main/res/raw/sfx_*.ogg 렌더링 스크립트.

사용자가 직접 가져온 `《글라스 테라 (Glass Terra)》 유리 ASMR 효과음 키트` HTML 안의
Web Audio 합성 엔진(voiceGlassTone · voiceOakTap · 온실 리버브 · 테마 조성)을
헤드리스 Chromium 의 OfflineAudioContext 로 **그대로** 렌더링해 앱의 SFX 24종을 만든다.

    python3 tools/render_kit_sfx.py --kit "/path/to/글라스 테라 유리 ASMR 효과음 키트.html"

필요 환경: playwright(+chromium), numpy, ffmpeg(libvorbis).
키트 HTML 의 기본 설정(테마 `sunlit` 햇살 온실 · C 메이저 펜타토닉, 볼륨 0.8,
리버브 0.32)을 그대로 쓴다. 키트의 「WAV 다운로드」 버튼과 똑같이 OfflineAudioContext 로
렌더링한 WAV 를 받아, 선형 피크 정규화(0.9, 클리핑 방지)만 거쳐 44.1kHz 스테레오
Vorbis(q4) 로 인코딩한다.

매핑 (앱 슬롯 ← 키트 효과음):
    sfx_select      ← pick                     타일 집기 (크리스탈 터치)
    sfx_place       ← place                    유리+오크 "툭, 달칵"
    sfx_ripple      ← (파생) ripple            파문 도착 — 두 음 상승 유리 블립
    sfx_explode     ← hammer                   망치 타격 + 유리 파편 반짝임
    sfx_chain1      ← combo 4단계 (G5)         연쇄 1단계
    sfx_chain2      ← combo 6단계 (C6)         연쇄 2단계
    sfx_chain3      ← combo 8단계 (E6)         연쇄 3단계
    sfx_chain4      ← combo 10단계 (A6)        연쇄 4단계
    sfx_clear       ← clear                    10개 클리어 수정 샤워
    sfx_fail        ← (파생) fail              부드러운 하강 3음
    sfx_error       ← noSpace                  공간 부족 나무 더블탭
    sfx_star        ← (파생) star              반짝이는 별 글린트
    sfx_prism       ← (파생) prism             무지갯빛 상승 마법 차임
    sfx_sunflower   ← (파생) sunflower         따뜻한 종소리 + 꽃잎 펄럭임
    sfx_seal_crack  ← iceCrack                 얇은 유리 크랙클
    sfx_seal_break  ← (파생) sealBreak         균열 + 유리 조각 해방 차임
    sfx_droplet     ← (파생) droplet           맑은 물방울 두 방울
    sfx_grow        ← (파생) grow              잎 바스락 + 상승 유리 3음
    sfx_bloom       ← (파생) bloom             개화 화음 + 반짝임
    sfx_scissors    ← (파생) scissors          두 번의 스닙 + 유리 스택 소멸
    sfx_refresh     ← unlock                   비단 리본 스냅 + 3음 딩
    sfx_chime       ← (파생) chime             uiTap 유리 구슬 탭 + 두 음 유리 차임 (C6 → E6)
    sfx_achieve     ← newDome                  테라리움 완성 오르골
    sfx_revive      ← comboCascade             10연쇄 상승 캐스케이드

파생 효과음은 키트 HTML 의 합성 함수(voiceGlassTone · voiceOakTap · 노이즈/리버브 버스)를
같은 설정으로 호출해 키트와 같은 음색·공간감으로 만든다(키트에 없는 앱 전용 이벤트).
"""
from __future__ import annotations

import argparse
import base64
import os
import shutil
import subprocess
import sys
import tempfile
import wave
from pathlib import Path

import numpy as np

SR = 44100
PEAK_TARGET = 0.9
HERE = Path(__file__).resolve().parent
DEFAULT_OUT = HERE.parent / "app" / "src" / "main" / "res" / "raw"

# 앱 슬롯 ← 키트 카드(data-wav) 효과음
DIRECT_CARDS = {
    "sfx_select": "pick",
    "sfx_place": "place",
    "sfx_explode": "hammer",
    "sfx_clear": "clear",
    "sfx_error": "noSpace",
    "sfx_seal_crack": "iceCrack",
    "sfx_refresh": "unlock",
    "sfx_achieve": "newDome",
}
# 앱 슬롯 ← 키트 combo N단계 (1-based) WAV
DIRECT_COMBO = {
    "sfx_chain1": 4,
    "sfx_chain2": 6,
    "sfx_chain3": 8,
    "sfx_chain4": 10,
}
# 앱 슬롯 ← 키트 10연쇄 전체 캐스케이드 WAV
DIRECT_CASCADE = {
    "sfx_revive": "comboCascade",
}
# 앱 슬롯 ← 파생 (estimate: 키트 estimateDuration 과 같은 의미 — 꼬리 패드 전 길이)
DERIVED_SLOTS = {
    "sfx_ripple": 0.50,
    "sfx_fail": 1.00,
    "sfx_star": 0.75,
    "sfx_prism": 1.05,
    "sfx_chime": 0.85,
    "sfx_sunflower": 1.35,
    "sfx_seal_break": 1.15,
    "sfx_droplet": 0.40,
    "sfx_grow": 0.85,
    "sfx_bloom": 1.55,
    "sfx_scissors": 0.62,
}

# 키트 IIFE 안의 합성 함수를 window.__kit 으로 꺼내고, 같은 버스/리버브 설정으로
# 파생 효과음을 렌더링하는 코드. (키트 HTML 의 downloadSfxWav 와 같은 그래프)
KIT_BRIDGE_JS = r"""
      window.__kit = {
        THEMES, voiceGlassTone, voiceOakTap, createNoiseBuffer,
        createConservatoryImpulse, encodeWav16, scheduleSfx, estimateDuration
      };
      window.__kitPalette = (function () {
        // 파생 효과음: 키트의 voiceGlassTone / voiceOakTap / 노이즈 + 같은 마스터 체인을 쓴다.
        function noise(ctx, dest, time, { dur, f0, f1, q = 1.6, gain = 0.05, attack = 0.01, decay = null }) {
          const n = ctx.createBufferSource();
          n.buffer = createNoiseBuffer(ctx, dur);
          const bp = ctx.createBiquadFilter();
          bp.type = 'bandpass';
          bp.frequency.setValueAtTime(f0, time);
          bp.frequency.exponentialRampToValueAtTime(f1, time + dur * 0.85);
          bp.Q.setValueAtTime(q, time);
          const g = ctx.createGain();
          g.gain.setValueAtTime(0.0001, time);
          g.gain.linearRampToValueAtTime(gain, time + attack);
          g.gain.exponentialRampToValueAtTime(0.0001, time + (decay || dur));
          n.connect(bp).connect(g).connect(dest);
          n.start(time);
          n.stop(time + dur + 0.01);
        }
        function drop(ctx, dest, t, f0, f1, dur, gain) {
          const osc = ctx.createOscillator();
          const g = ctx.createGain();
          osc.type = 'sine';
          osc.frequency.setValueAtTime(f0, t);
          osc.frequency.exponentialRampToValueAtTime(f1, t + dur * 0.8);
          g.gain.setValueAtTime(0.0001, t);
          g.gain.linearRampToValueAtTime(gain, t + 0.002);
          g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
          osc.connect(g).connect(dest);
          osc.start(t);
          osc.stop(t + dur + 0.01);
        }
        return {
          // 파문 도착: 부드럽게 올라가는 두 음 유리 블립 (A5 → C6)
          ripple(ctx, dest, now, theme) {
            const n = theme.comboNotes;
            voiceGlassTone(ctx, dest, now, n[4].freq, {
              duration: 0.15, gain: 0.11, shimmerRatio: 2.756, shimmerGain: 0.16, octaveGain: 0.10
            });
            voiceGlassTone(ctx, dest, now + 0.045, n[5].freq, {
              duration: 0.20, gain: 0.13, shimmerRatio: 2.756, shimmerGain: 0.18, octaveGain: 0.12
            });
            return 0.45;
          },
          // 실패: 부드러운 하강 3음 (G5 → E5 → C5) + 낮은 오크 마무리
          fail(ctx, dest, now, theme) {
            const n = theme.comboNotes;
            [n[3].freq, n[2].freq, n[0].freq].forEach((f, i) => {
              voiceGlassTone(ctx, dest, now + i * 0.16, f, {
                duration: 0.55 + i * 0.08, gain: 0.13, shimmerRatio: 2.0, shimmerGain: 0.10, octaveGain: 0.10
              });
            });
            voiceOakTap(ctx, dest, now + 0.34, {
              startFreq: theme.noSpacePair[0], endFreq: theme.noSpacePair[0] * 0.8,
              duration: 0.16, gain: 0.18, filterFreq: 480
            });
            return 1.0;
          },
          // 별 획득: clearBurst 고음 3개를 아주 짧게 반짝 (E6 → G6 → C7)
          star(ctx, dest, now, theme) {
            const c = theme.clearBurst;
            [c[4], c[5], c[7]].forEach((f, i) => {
              voiceGlassTone(ctx, dest, now + i * 0.045, f, {
                duration: 0.30 + i * 0.06, gain: 0.085 - i * 0.008,
                shimmerRatio: 2.0, shimmerGain: 0.20, octaveGain: 0.08
              });
            });
            return 0.70;
          },
          // 프리즘: 무지갯빛 상승 차임 — clearBurst 앞 5음을 촘촘히 + 비단 스윕
          prism(ctx, dest, now, theme) {
            const c = theme.clearBurst;
            [0, 1, 2, 4, 5].forEach((ci, i) => {
              voiceGlassTone(ctx, dest, now + i * 0.045, c[ci], {
                duration: 0.50 + i * 0.05, gain: 0.13 - i * 0.008,
                shimmerRatio: 2.756, shimmerGain: 0.26, octaveGain: 0.16
              });
            });
            noise(ctx, dest, now, { dur: 0.22, f0: 1800, f1: 6200, q: 1.6, gain: 0.045, attack: 0.04, decay: 0.22 });
            return 1.05;
          },
          // 태양꽃: 따뜻한 오크 + domeChord 4음 종소리 + 꽃잎 펄럭임
          sunflower(ctx, dest, now, theme) {
            const d = theme.domeChord;
            voiceOakTap(ctx, dest, now, { startFreq: 230, endFreq: 110, duration: 0.15, gain: 0.16, filterFreq: 620 });
            [d[2], d[3], d[4], d[5]].forEach((f, i) => {
              voiceGlassTone(ctx, dest, now + 0.01 + i * 0.075, f, {
                duration: 0.95 - i * 0.04, gain: i === 3 ? 0.15 : 0.13,
                shimmerRatio: 2.0, shimmerGain: 0.16, octaveGain: 0.18
              });
            });
            noise(ctx, dest, now + 0.04, { dur: 0.28, f0: 3200, f1: 5200, q: 1.4, gain: 0.035, attack: 0.06, decay: 0.30 });
            return 1.35;
          },
          // 봉인 해제: 크랙 버스트 + 낮은 오크 + 유리 조각 차임 + 해방 글린트
          seal_break(ctx, dest, now, theme) {
            const root = theme.comboNotes[0].freq;
            [0, 0.026, 0.058, 0.10, 0.15].forEach((dt, i) => {
              const n = ctx.createBufferSource();
              n.buffer = createNoiseBuffer(ctx, 0.05 + i * 0.008);
              const bp = ctx.createBiquadFilter();
              bp.type = 'bandpass';
              bp.frequency.setValueAtTime(3000 + i * 820, now + dt);
              bp.Q.setValueAtTime(2.4, now + dt);
              const ng = ctx.createGain();
              ng.gain.setValueAtTime(0.001, now + dt);
              ng.gain.linearRampToValueAtTime(0.20 - i * 0.03, now + dt + 0.002);
              ng.gain.exponentialRampToValueAtTime(0.0001, now + dt + 0.045);
              n.connect(bp).connect(ng).connect(dest);
              n.start(now + dt);
              n.stop(now + dt + 0.06);
            });
            voiceOakTap(ctx, dest, now + 0.02, { startFreq: 175, endFreq: 80, duration: 0.15, gain: 0.22, filterFreq: 500 });
            [2, 2.5, 3, 3.75, 4.5, 5.25].forEach((m, i) => {
              voiceGlassTone(ctx, dest, now + 0.03 + i * 0.042, root * m, {
                duration: 0.42 + i * 0.07, gain: 0.10 - i * 0.010,
                shimmerRatio: 2.85, shimmerGain: 0.24, octaveGain: 0.10
              });
            });
            voiceGlassTone(ctx, dest, now + 0.20, theme.unlockPair[2] * 1.5, {
              duration: 0.75, gain: 0.075, shimmerRatio: 2.0, shimmerGain: 0.22, octaveGain: 0.08
            });
            return 1.15;
          },
          // 물방울: uiTap 과 같은 사인 글라스 비드 스타일의 물방울 두 방울 + 유리 울림
          droplet(ctx, dest, now, theme) {
            drop(ctx, dest, now, 920, 1680, 0.065, 0.28);
            voiceGlassTone(ctx, dest, now + 0.01, theme.comboNotes[8].freq, {
              duration: 0.30, gain: 0.11, shimmerRatio: 2.0, shimmerGain: 0.16, octaveGain: 0.07
            });
            drop(ctx, dest, now + 0.11, 1320, 2100, 0.06, 0.15);
            return 0.40;
          },
          // 온실 식물 탭: kit uiTap 사인 글라스 비드 클릭 + 두 음 유리 차임 (C6 → E6)
          chime(ctx, dest, now, theme) {
            const osc = ctx.createOscillator();
            const g = ctx.createGain();
            osc.type = 'sine';
            osc.frequency.setValueAtTime(1480, now);
            osc.frequency.exponentialRampToValueAtTime(980, now + 0.042);
            g.gain.setValueAtTime(0.0001, now);
            g.gain.linearRampToValueAtTime(0.11, now + 0.002);
            g.gain.exponentialRampToValueAtTime(0.0001, now + 0.05);
            osc.connect(g).connect(dest);
            osc.start(now);
            osc.stop(now + 0.055);
            const n = theme.comboNotes;
            voiceGlassTone(ctx, dest, now + 0.01, n[5].freq, {
              duration: 0.55, gain: 0.15, shimmerRatio: 2.756, shimmerGain: 0.22, octaveGain: 0.14
            });
            voiceGlassTone(ctx, dest, now + 0.085, n[7].freq, {
              duration: 0.62, gain: 0.14, shimmerRatio: 2.756, shimmerGain: 0.24, octaveGain: 0.15
            });
            return 0.85;
          },
          // 성장: 잎 바스락 스윕 + 상승 3음 (E5 → G5 → C6)
          grow(ctx, dest, now, theme) {
            noise(ctx, dest, now, { dur: 0.30, f0: 1500, f1: 4200, q: 1.2, gain: 0.05, attack: 0.06, decay: 0.30 });
            const n = theme.comboNotes;
            [n[2], n[3], n[5]].forEach((note, i) => {
              voiceGlassTone(ctx, dest, now + 0.03 + i * 0.085, note.freq, {
                duration: 0.42 + i * 0.08, gain: 0.11 + i * 0.015,
                shimmerRatio: 2.756, shimmerGain: 0.18, octaveGain: 0.12
              });
            });
            return 0.85;
          },
          // 개화: domeChord 5음 미니 오르골 + 반짝임 더스트
          bloom(ctx, dest, now, theme) {
            const d = theme.domeChord;
            [2, 3, 4, 5, 6].forEach((ci, i) => {
              voiceGlassTone(ctx, dest, now + i * 0.085, d[ci], {
                duration: 1.05 - i * 0.04, gain: i === 4 ? 0.15 : 0.12,
                shimmerRatio: 2.0, shimmerGain: 0.18, octaveGain: 0.16
              });
            });
            [d[6] * 1.5, d[6] * 2].forEach((f, i) => {
              voiceGlassTone(ctx, dest, now + 0.38 + i * 0.07, f, {
                duration: 0.45, gain: 0.05, shimmerRatio: 2.0, shimmerGain: 0.12, octaveGain: 0.05
              });
            });
            return 1.55;
          },
          // 가위: 두 번의 스닙(고역 밴드패스 노이즈 + 메탈 링) + 유리 스택 소멸 틴클
          scissors(ctx, dest, now, theme) {
            function snip(t, base) {
              const n = ctx.createBufferSource();
              n.buffer = createNoiseBuffer(ctx, 0.055);
              const bp = ctx.createBiquadFilter();
              bp.type = 'bandpass';
              bp.frequency.setValueAtTime(base, t);
              bp.frequency.exponentialRampToValueAtTime(base * 0.55, t + 0.045);
              bp.Q.setValueAtTime(4.0, t);
              const ng = ctx.createGain();
              ng.gain.setValueAtTime(0.001, t);
              ng.gain.linearRampToValueAtTime(0.20, t + 0.002);
              ng.gain.exponentialRampToValueAtTime(0.0001, t + 0.05);
              n.connect(bp).connect(ng).connect(dest);
              n.start(t);
              n.stop(t + 0.06);
              voiceGlassTone(ctx, dest, t, base * 1.6, { duration: 0.09, gain: 0.05, shimmerRatio: 2.0, shimmerGain: 0.12, octaveGain: 0.03 });
            }
            snip(now, 4200);
            snip(now + 0.11, 5200);
            [1760, 1568, 1318.51, 1174.66].forEach((f, i) => {
              voiceGlassTone(ctx, dest, now + 0.16 + i * 0.035, f, {
                duration: 0.22 + i * 0.03, gain: 0.06 - i * 0.011,
                shimmerRatio: 2.9, shimmerGain: 0.16, octaveGain: 0.04
              });
            });
            return 0.62;
          }
        };
      })();

      window.__renderDerivedToBase64 = async function (id, est, themeKey) {
        const K = window.__kit;
        const SR = 44100;
        const volume = 0.8, reverb = 0.32;
        const tailPad = reverb > 0 ? 1.15 : 0.25;
        const octx = new OfflineAudioContext(2, Math.ceil(SR * (est + tailPad)), SR);
        const mGain = octx.createGain(); mGain.gain.value = Math.max(0.2, volume);
        const dGain = octx.createGain(); dGain.gain.value = 1.0 - reverb * 0.22;
        const wGain = octx.createGain(); wGain.gain.value = reverb * 0.55;
        const conv = octx.createConvolver();
        conv.buffer = createConservatoryImpulse(octx, 1.2, 3.2);
        const bus = octx.createGain();
        bus.connect(dGain); bus.connect(conv); conv.connect(wGain);
        dGain.connect(mGain); wGain.connect(mGain); mGain.connect(octx.destination);
        window.__kitPalette[id](octx, bus, 0.01, K.THEMES[themeKey] || K.THEMES.sunlit);
        const rendered = await octx.startRendering();
        const blob = K.encodeWav16(rendered);
        const bytes = new Uint8Array(await blob.arrayBuffer());
        // 여러 번의 자동 <a download> 는 Chromium 이 차단할 수 있어 base64 로 돌려준다.
        let s = '';
        const chunk = 0x8000;
        for (let i = 0; i < bytes.length; i += chunk) {
          s += String.fromCharCode.apply(null, bytes.subarray(i, i + chunk));
        }
        return btoa(s);
      };
"""


def _decode_wav(path: Path) -> tuple[np.ndarray, int]:
    with wave.open(str(path), "rb") as w:
        ch = w.getnchannels()
        sr = w.getframerate()
        sw = w.getsampwidth()
        n = w.getnframes()
        raw = w.readframes(n)
    if sw != 2:
        raise ValueError(f"16-bit WAV 만 지원합니다: {path} ({sw * 8}-bit)")
    data = np.frombuffer(raw, dtype="<i2").astype(np.float64) / 32768.0
    return data.reshape(-1, ch), sr


def _write_wav16(path: Path, data: np.ndarray, sr: int) -> None:
    ch = 1 if data.ndim == 1 else data.shape[1]
    ints = np.clip(np.round(data * 32767.0), -32768, 32767).astype("<i2")
    with wave.open(str(path), "wb") as w:
        w.setnchannels(ch)
        w.setsampwidth(2)
        w.setframerate(sr)
        w.writeframes(ints.tobytes())


def _encode_ogg(wav_path: Path, ogg_path: Path) -> None:
    subprocess.run(
        [
            "ffmpeg", "-y", "-loglevel", "error", "-i", str(wav_path),
            "-c:a", "libvorbis", "-q:a", "4", "-ar", str(SR), "-ac", "2",
            "-map_metadata", "-1", str(ogg_path),
        ],
        check=True,
    )


def _normalize_to_ogg(src_wav: Path, ogg_path: Path, work: Path, name: str, peak_target: float) -> dict:
    data, sr = _decode_wav(src_wav)
    if data.shape[1] == 1:
        data = np.repeat(data, 2, axis=1)
    raw_peak = float(np.max(np.abs(data))) if data.size else 0.0
    raw_rms = float(np.sqrt(np.mean(data ** 2))) if data.size else 0.0
    gain = (peak_target / raw_peak) if raw_peak > 1e-9 else 1.0
    out = data * gain
    peak_after = float(np.max(np.abs(out)))
    if peak_after > 1.0:
        out = np.clip(out, -1.0, 1.0)
        peak_after = float(np.max(np.abs(out)))
    rms_after = float(np.sqrt(np.mean(out ** 2)))
    norm_wav = work / f"{name}.norm.wav"
    _write_wav16(norm_wav, out, sr)
    _encode_ogg(norm_wav, ogg_path)
    return {
        "dur": len(data) / sr,
        "raw_peak": raw_peak,
        "raw_rms": raw_rms,
        "gain_db": 20 * np.log10(gain) if gain > 0 else 0,
        "peak_after": peak_after,
        "rms_after_db": 20 * np.log10(rms_after + 1e-12),
        "bytes": ogg_path.stat().st_size,
    }


def render(kit_html: Path, out_dir: Path, theme: str = "sunlit", peak_target: float = PEAK_TARGET,
           keep_wav_dir: Path | None = None) -> int:
    try:
        from playwright.sync_api import sync_playwright
    except ImportError as e:  # pragma: no cover
        print("playwright 가 필요합니다: pip install playwright && playwright install chromium", file=sys.stderr)
        raise SystemExit(1) from e

    os.makedirs(out_dir, exist_ok=True)
    html = kit_html.read_text(encoding="utf-8")
    marker = "      bindControls();\n    })();"
    if marker not in html:
        print("키트 HTML 에서 스크립트 끝 지점을 찾지 못했습니다.", file=sys.stderr)
        return 1

    work_ctx = tempfile.TemporaryDirectory()
    work = Path(work_ctx.name)
    try:
        # 키트 원본은 건드리지 않고, 합성 함수를 window.__kit 으로 꺼낸 사본을 만든다.
        patched = html.replace(marker, "      bindControls();\n" + KIT_BRIDGE_JS + "    })();", 1)
        patched_html = work / "kit_patched.html"
        patched_html.write_text(patched, encoding="utf-8")

        raw_wavs: dict[str, Path] = {}

        with sync_playwright() as p:
            browser = p.chromium.launch(
                headless=True,
                args=["--no-sandbox", "--autoplay-policy=no-user-gesture-required"],
            )
            ctx = browser.new_context(accept_downloads=True)
            page = ctx.new_page()
            page.goto(patched_html.as_uri())
            page.wait_for_function("document.querySelectorAll('[data-wav]').length >= 9 && !!window.__kit")

            # 테마 버튼 클릭 (기본 sunlit 이 active)
            if theme != "sunlit":
                page.click(f'.theme-btn[data-theme="{theme}"]')

            # 1) 카드 효과음: 키트의 「WAV 다운로드」 버튼으로 그대로 받는다.
            for slot, kit_id in DIRECT_CARDS.items():
                with page.expect_download(timeout=60000) as dl:
                    page.click(f'[data-wav="{kit_id}"]')
                d = dl.value
                dest = work / f"{slot}.src.wav"
                d.save_as(str(dest))
                raw_wavs[slot] = dest

            # 2) combo N단계: 콤보 래더 버튼으로 state.comboIndex 를 맞춘 뒤 WAV 다운로드.
            #    combo-step[k] 클릭 → comboIndex = (k + 1) % 10 → 다운로드는 combo_(comboIndex+1).
            for slot, step_1based in DIRECT_COMBO.items():
                k = (step_1based - 2) % 10
                page.query_selector_all(".combo-step")[k].click()
                with page.expect_download(timeout=60000) as dl:
                    page.click("#btnWavComboStep")
                d = dl.value
                if f"_combo_{step_1based}.wav" not in d.suggested_filename:
                    raise RuntimeError(f"combo 단계 불일치: {slot} 기대 {step_1based}, 받은 파일 {d.suggested_filename}")
                dest = work / f"{slot}.src.wav"
                d.save_as(str(dest))
                raw_wavs[slot] = dest

            # 3) 10연쇄 전체 캐스케이드
            for slot in DIRECT_CASCADE:
                with page.expect_download(timeout=60000) as dl:
                    page.click("#btnWavComboCascade")
                d = dl.value
                dest = work / f"{slot}.src.wav"
                d.save_as(str(dest))
                raw_wavs[slot] = dest

            # 4) 파생 효과음: 키트 합성 함수 + 같은 마스터 체인으로 OfflineAudioContext 렌더
            for slot, est in DERIVED_SLOTS.items():
                derived_id = slot[len("sfx_"):]
                wav_b64 = page.evaluate(
                    "async ([id, est, theme]) => await window.__renderDerivedToBase64(id, est, theme)",
                    [derived_id, est, theme],
                )
                dest = work / f"{slot}.src.wav"
                dest.write_bytes(base64.b64decode(wav_b64))
                raw_wavs[slot] = dest

            browser.close()

        expected = (
            set(DIRECT_CARDS) | set(DIRECT_COMBO) | set(DIRECT_CASCADE) | set(DERIVED_SLOTS)
        )
        missing = expected - set(raw_wavs)
        if missing:
            print(f"렌더링 누락: {sorted(missing)}", file=sys.stderr)
            return 1

        if keep_wav_dir is not None:
            os.makedirs(keep_wav_dir, exist_ok=True)
            for slot, src in raw_wavs.items():
                shutil.copy2(src, keep_wav_dir / f"{slot}.wav")

        print(f"{'slot':16s} {'source':22s} {'dur':>6s} {'raw pk':>7s} {'gain':>7s} {'peak':>6s} {'rms':>8s} {'bytes':>7s}")
        for slot in sorted(expected):
            source = DIRECT_CARDS.get(slot) or (
                f"combo {DIRECT_COMBO[slot]}" if slot in DIRECT_COMBO else
                "comboCascade" if slot in DIRECT_CASCADE else "derived")
            ogg = out_dir / f"{slot}.ogg"
            m = _normalize_to_ogg(raw_wavs[slot], ogg, work, slot, peak_target)
            print(
                f"{slot + '.ogg':16s} {source:22s} {m['dur']:5.2f}s {m['raw_peak']:7.3f} "
                f"{m['gain_db']:+6.1f}dB {m['peak_after']:6.3f} {m['rms_after_db']:6.1f}dB {m['bytes']:7d}"
            )
        return 0
    finally:
        work_ctx.cleanup()


def main() -> int:
    ap = argparse.ArgumentParser(description="GLASS TERRA 유리 ASMR 효과음 키트 → res/raw/*.ogg")
    ap.add_argument("--kit", required=True, help="효과음 키트 HTML 파일 경로")
    ap.add_argument("--out", default=str(DEFAULT_OUT), help="출력 폴더 (기본: app/src/main/res/raw)")
    ap.add_argument("--theme", default="sunlit", choices=["sunlit", "autumn", "moonlit"], help="키트 테마 (기본 sunlit)")
    ap.add_argument("--peak", type=float, default=PEAK_TARGET, help="정규화 목표 피크 (기본 0.9)")
    ap.add_argument("--keep-wav", default=None, help="정규화 전 키트 원본 WAV 를 보관할 폴더(선택)")
    args = ap.parse_args()
    return render(Path(args.kit), Path(args.out), theme=args.theme, peak_target=args.peak,
                  keep_wav_dir=Path(args.keep_wav) if args.keep_wav else None)


if __name__ == "__main__":
    sys.exit(main())
