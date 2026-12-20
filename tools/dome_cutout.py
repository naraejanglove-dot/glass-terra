#!/usr/bin/env python3
"""GLASS TERRA — 유리 돔 테라리움 일러스트 배경 제거·WebP 변환 스크립트 (v13).

`images` 로 만든 `tools/art/dome_{id}_raw.png` · `tools/art/clear_dome_raw.png`
(단색 흰 배경)에서 가장자리와 이어진 흰 배경만 flood-fill 로 제거하고,
외곽선을 부드럽게 안티앨리어싱한 뒤 정해진 캔버스에 맞춰 잘라
`app/src/main/res/drawable-nodpi/{id}.webp` 로 저장한다.
(인물·미소녀 없음 — 유리 돔 테라리움·꽃 일러스트만.)

`plant_cutout.py` 와 같은 방식이되, 돔 유리 안쪽은 장면(초록·꽃·조명)이 채워져
있으므로 안쪽 흰 구멍 제거는 하지 않고 가장자리와 이어진 배경만 지운다.

사용법:
    python3 tools/dome_cutout.py                     # 5종 전부
    python3 tools/dome_cutout.py dome_sunlit ...     # 지정한 이름만
"""
from __future__ import annotations

import sys
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "tools" / "art"
OUT = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"

# 이름 → (원본 파일, 출력 파일, 가로, 세로)
DOMES: dict[str, tuple[str, str, int, int]] = {
    "dome_sunlit": ("dome_sunlit_raw.png", "dome_sunlit.webp", 720, 960),
    "dome_autumn": ("dome_autumn_raw.png", "dome_autumn.webp", 720, 960),
    "dome_moonlit": ("dome_moonlit_raw.png", "dome_moonlit.webp", 720, 960),
    "dome_winter": ("dome_winter_raw.png", "dome_winter.webp", 720, 960),
    "clear_dome": ("clear_dome_raw.png", "clear_dome.webp", 720, 720),
}

# 가장자리 여백 비율(잘림 방지) — 돔 테두리 광택이 살짝 잘리지 않게 3% 여유
PAD = 0.03


def cutout(src: Path, dst: Path, out_w: int, out_h: int, glow: bool = False) -> dict:
    bgr = cv2.imread(str(src), cv2.IMREAD_COLOR)
    if bgr is None:
        raise SystemExit(f"이미지를 읽을 수 없습니다: {src}")
    h, w = bgr.shape[:2]

    # 1) 모서리 4곳의 배경색 추정(흰색·크림 계열)
    corners = np.array([bgr[2, 2], bgr[2, w - 3], bgr[h - 3, 2], bgr[h - 3, w - 3]], dtype=np.float32)
    bg = np.median(corners, axis=0)
    f = bgr.astype(np.float32)
    diff = np.abs(f - bg[None, None, :]).max(axis=2)
    bright = f.min(axis=2)
    sat = f.max(axis=2) - bright
    # 배경과 가까운 아주 밝은 픽셀. (clear_dome 의 은은한 크림빛 빛무리까지 배경으로 보도록
    # diff 허용치를 22 로 두되, 유리 돔의 하늘빛·금빛 테두리(채도·색차 큼)는 보호된다.)
    bg_like = ((diff <= 22.0) & (bright >= 234.0) & (sat <= 30.0)).astype(np.uint8)

    # 2) 가장자리에서 이어진 배경만 flood-fill 로 확정 (돔 안쪽 장면 보호)
    flood_mask = np.zeros((h + 2, w + 2), np.uint8)
    bg_like_copy = bg_like.copy()
    step = 2
    for x in range(0, w, step):
        for sx, sy in ((x, 0), (x, h - 1)):
            if bg_like_copy[sy, sx] == 1:
                cv2.floodFill(bg_like_copy, flood_mask, (sx, sy), 2)
    for y in range(0, h, step):
        for sx, sy in ((0, y), (w - 1, y)):
            if bg_like_copy[sy, sx] == 1:
                cv2.floodFill(bg_like_copy, flood_mask, (sx, sy), 2)
    bg_connected = bg_like_copy == 2

    if glow:
        # clear_dome: 유리 돔 바깥으로 퍼지는 크림빛 빛무리·광선이 배경 플러드필을 막아
        # 흰 광선 조각이 남는다. 밝고 채도 낮은 픽셀(빛무리 포함)을 전역으로 배경으로 보고,
        # 가장 큰 덩어리만 남긴 뒤 구멍을 메우고 윤곽을 가우시안으로 매끄럽게 다듬는다.
        bg_mask = (bright >= 215.0) & (sat <= 46.0)
        fg = (~bg_mask).astype(np.uint8) * 255
        fg = cv2.morphologyEx(fg, cv2.MORPH_CLOSE, np.ones((9, 9), np.uint8))
        num, labels, stats, _ = cv2.connectedComponentsWithStats(fg, connectivity=8)
        if num > 1:
            main = 1 + int(np.argmax(stats[1:, cv2.CC_STAT_AREA]))
            fg = ((labels == main) * 255).astype(np.uint8)
        contours, _ = cv2.findContours(fg, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
        filled0 = np.zeros_like(fg)
        cv2.drawContours(filled0, contours, -1, 255, thickness=cv2.FILLED)
        bl = cv2.GaussianBlur(filled0.astype(np.float32), (0, 0), 3.0)
        sm = (bl > 255.0 * 0.5).astype(np.uint8) * 255
        contours2, _ = cv2.findContours(sm, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
        filled2 = np.zeros_like(sm)
        cv2.drawContours(filled2, contours2, -1, 255, thickness=cv2.FILLED)
        fg = filled2
    else:
        bg_mask = bg_connected.copy()
        fg = (~bg_mask).astype(np.uint8) * 255

    # 4) 잡티 제거 — 가장 큰 연결 성분만 남긴다(돔 + 받침 한 덩어리)
    fg = cv2.morphologyEx(fg, cv2.MORPH_OPEN, np.ones((3, 3), np.uint8))
    num, labels, stats, _ = cv2.connectedComponentsWithStats(fg, connectivity=8)
    if num > 1:
        areas = stats[1:, cv2.CC_STAT_AREA]
        main = 1 + int(np.argmax(areas))
        keep = labels == main
        for i in range(1, num):
            if i != main and stats[i, cv2.CC_STAT_AREA] >= 1200:
                keep |= labels == i
        fg = keep.astype(np.uint8) * 255

    # 5) 안쪽 구멍 메우기 (유리 광택으로 뚫린 작은 배경 얼룩 방지)
    contours, _ = cv2.findContours(fg, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    filled = np.zeros_like(fg)
    cv2.drawContours(filled, contours, -1, 255, thickness=cv2.FILLED)
    fg = filled

    # 6) 부드러운 알파 + 흰 테두리 색 번짐 제거
    fg = cv2.morphologyEx(fg, cv2.MORPH_CLOSE, np.ones((3, 3), np.uint8))
    dist_in = cv2.distanceTransform(fg, cv2.DIST_L2, 5)
    core = dist_in >= 3.0
    if not core.any():
        core = dist_in >= dist_in.max() * 0.5
    rgb = bgr[:, :, ::-1].astype(np.float32)
    src_not_core = (~core).astype(np.uint8)
    _, labels_dt = cv2.distanceTransformWithLabels(src_not_core, cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
    core_ys, core_xs = np.where(core)
    core_labels = labels_dt[core_ys, core_xs]
    lut_y = np.zeros(int(labels_dt.max()) + 1, np.int32)
    lut_x = np.zeros(int(labels_dt.max()) + 1, np.int32)
    lut_y[core_labels] = core_ys
    lut_x[core_labels] = core_xs
    near_y = lut_y[labels_dt]
    near_x = lut_x[labels_dt]
    rgb_edge = rgb[near_y, near_x]
    rgb = np.where(core[:, :, None], rgb, rgb_edge)

    alpha = np.clip((dist_in - 1.05) / 1.35, 0.0, 1.0)
    alpha = cv2.GaussianBlur(alpha.astype(np.float32), (0, 0), 0.55)
    alpha = np.clip((alpha - 0.04) / 0.94, 0.0, 1.0)
    alpha[alpha < 0.02] = 0.0

    # 7) RGBA 조합 + 크롭
    rgba = np.dstack([rgb, alpha * 255.0]).astype(np.uint8)
    ys, xs = np.where(alpha > 0.02)
    if len(xs) == 0:
        raise SystemExit(f"전경을 찾지 못했습니다: {src}")
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    rgba = rgba[y0:y1, x0:x1]
    ch, cw = rgba.shape[:2]

    # 8) 출력 캔버스 가운데 배치 (여백 PAD)
    canvas = np.zeros((out_h, out_w, 4), np.uint8)
    scale = min(out_w * (1 - PAD * 2) / cw, out_h * (1 - PAD * 2) / ch)
    nw, nh = max(1, int(round(cw * scale))), max(1, int(round(ch * scale)))
    pil = Image.fromarray(rgba, "RGBA").resize((nw, nh), Image.LANCZOS)
    ox = (out_w - nw) // 2
    oy = (out_h - nh) // 2
    canvas[oy:oy + nh, ox:ox + nw] = np.array(pil)

    dst.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(canvas, "RGBA").save(dst, "WEBP", quality=92, method=6)
    return {
        "src": f"{w}x{h}", "crop": f"{cw}x{ch}", "out": f"{out_w}x{out_h}",
        "bytes": dst.stat().st_size,
        "opaque%": round(float((alpha > 0.5).mean() * 100), 1),
    }


def main() -> None:
    ids = sys.argv[1:] or list(DOMES.keys())
    for did in ids:
        if did not in DOMES:
            print(f"[skip] 알 수 없는 이름: {did}")
            continue
        src_name, dst_name, ow, oh = DOMES[did]
        src = ART / src_name
        dst = OUT / dst_name
        if not src.exists():
            print(f"[skip] {did}: {src} 없음")
            continue
        info = cutout(src, dst, ow, oh, glow=(did == "clear_dome"))
        print(f"[ok] {did}: {info}")


if __name__ == "__main__":
    main()
