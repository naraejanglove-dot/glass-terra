#!/usr/bin/env python3
"""GLASS TERRA — 식물 보태니컬 일러스트 배경 제거·WebP 변환 스크립트.

`images` 로 만든 `tools/art/plant_{id}_raw.png` (단색 흰 배경)에서
가장자리와 이어진 흰 배경만 flood-fill 로 제거하고, 외곽선을 부드럽게
안티앨리어싱한 뒤 3:4 비율로 잘라 `app/src/main/res/drawable-nodpi/plant_{id}.webp`
로 저장한다. (인물·미소녀 없음 — 식물·화분만.)

사용법:
    python3 tools/plant_cutout.py                 # 12종 전부
    python3 tools/plant_cutout.py sunfern ...     # 지정한 id만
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

PLANTS = [
    "sunfern", "dewbell", "glasslily",
    "maplebonsai", "pumpkinlantern", "goldchrys",
    "moonmoss", "starorchid", "crystalfern",
    "frostpine", "iciclebell", "icelily",
]

# 꽃잎·화분이 흰색/연회색에 가까운 식물 — 잎 사이 흰 배경 구멍 자동 제거를 끄고
# 가장자리와 이어진 배경만 지운다(흰 꽃잎·연회색 화분에 구멍이 뚫리지 않게).
PALE_PLANTS = {"glasslily", "iciclebell", "icelily", "frostpine", "crystalfern"}

# 출력 캔버스(세로 3:4) — 온실 148dp·도감 104dp 표시에 3x 기기까지 선명하게
OUT_W, OUT_H = 600, 800


def cutout(src: Path, dst: Path, strict: bool = False) -> dict:
    bgr = cv2.imread(str(src), cv2.IMREAD_COLOR)
    if bgr is None:
        raise SystemExit(f"이미지를 읽을 수 없습니다: {src}")
    h, w = bgr.shape[:2]

    # 1) 모서리 4곳의 배경색 추정(흰색 계열)
    corners = np.array([bgr[2, 2], bgr[2, w - 3], bgr[h - 3, 2], bgr[h - 3, w - 3]], dtype=np.float32)
    bg = np.median(corners, axis=0)
    # 배경과의 차이(최대 채널 차 + 밝은 쪽 가중) — 흰 배경에서 가까운 픽셀
    diff = np.abs(bgr.astype(np.float32) - bg[None, None, :]).max(axis=2)
    bright = bgr.astype(np.float32).min(axis=2)
    sat = bgr.astype(np.float32).max(axis=2) - bright
    bg_like = ((diff <= 26.0) & (bright >= 232.0)).astype(np.uint8)

    # 2) 가장자리에서 이어진 배경만 flood-fill 로 확정 (식물 안쪽 흰 꽃잎 보호)
    flood_mask = np.zeros((h + 2, w + 2), np.uint8)
    bg_like_copy = bg_like.copy()
    for x in range(0, w, 3):
        for sx, sy in ((x, 0), (x, h - 1)):
            if bg_like_copy[sy, sx] == 1:
                cv2.floodFill(bg_like_copy, flood_mask, (sx, sy), 2)
    for y in range(0, h, 3):
        for sx, sy in ((0, y), (w - 1, y)):
            if bg_like_copy[sy, sx] == 1:
                cv2.floodFill(bg_like_copy, flood_mask, (sx, sy), 2)
    bg_connected = (bg_like_copy == 2)
    # 잎사귀 사이에 갇힌 흰 배경 구멍 제거: 가장자리와 이어지지 않았어도 채도가 아주 낮고 밝은 순백 픽셀은
    # 배경 구멍으로 보고, 그 주변의 안티앨리어싱된 밝은 테두리까지 히스테리시스로 포함한다.
    # (골든 하이라이트·꽃잎은 채도가 더 높거나 어두워서 보호된다.)
    enclosed = ~bg_connected
    pocket_core = enclosed & (bright >= 235.0) & (sat <= 14.0) & (diff <= 26.0)
    grow = cv2.dilate(pocket_core.astype(np.uint8), np.ones((5, 5), np.uint8)) > 0
    pocket = pocket_core | (enclosed & grow & (bright >= 228.0) & (sat <= 32.0))
    if strict:
        # 흰 꽃잎·연회색 화분이 있는 식물: 갇힌 흰 덩어리 중 '거의 순백(>=250, 채도<=4)' 픽셀 비율이
        # 높은 것만 진짜 배경 구멍으로 보고 지운다. 꽃잎 하이라이트는 밝기·채도 분포가 달라 보호된다.
        n_c, lab_c, st_c, _ = cv2.connectedComponentsWithStats(pocket_core.astype(np.uint8), connectivity=8)
        pure = (bright >= 250.0) & (sat <= 4.0)
        sel = np.zeros((h, w), bool)
        for i in range(1, n_c):
            area = st_c[i, cv2.CC_STAT_AREA]
            if area < 24:
                continue
            comp = lab_c == i
            if pure[comp].mean() >= 0.60:
                sel |= comp
        grow2 = cv2.dilate(sel.astype(np.uint8), np.ones((3, 3), np.uint8)) > 0
        pocket = sel | (enclosed & grow2 & (bright >= 230.0) & (sat <= 22.0))
    bg_mask = bg_connected | pocket

    fg = (~bg_mask).astype(np.uint8) * 255

    # 3) 잡티 제거 — 가장 큰 연결 성분만 남긴다(화분+식물 한 덩어리)
    fg = cv2.morphologyEx(fg, cv2.MORPH_OPEN, np.ones((3, 3), np.uint8))
    num, labels, stats, _ = cv2.connectedComponentsWithStats(fg, connectivity=8)
    if num > 1:
        areas = stats[1:, cv2.CC_STAT_AREA]
        main = 1 + int(np.argmax(areas))
        keep = labels == main
        for i in range(1, num):
            if i != main and stats[i, cv2.CC_STAT_AREA] >= 900:
                keep |= labels == i
        fg = keep.astype(np.uint8) * 255

    # 4) 부드러운 알파 + 흰 테두리 색 번짐 제거
    fg = cv2.morphologyEx(fg, cv2.MORPH_CLOSE, np.ones((3, 3), np.uint8))
    dist_in = cv2.distanceTransform(fg, cv2.DIST_L2, 5)
    # 가장자리 2.5px 안쪽(core)에서만 원래 색을 쓰고, 그 사이 가장자리 픽셀은 가까운 core 색을 빌려 흰 번짐을 없앤다.
    core = (dist_in >= 3.0)
    if not core.any():
        core = dist_in >= dist_in.max() * 0.5
    rgb = bgr[:, :, ::-1].astype(np.float32)
    src_not_core = (~core).astype(np.uint8)
    _, labels_dt = cv2.distanceTransformWithLabels(src_not_core, cv2.DIST_L2, 5, labelType=cv2.DIST_LABEL_PIXEL)
    # 라벨 → core 픽셀 좌표 매핑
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

    # 5) RGBA 조합 + 크롭
    rgba = np.dstack([rgb, alpha * 255.0]).astype(np.uint8)
    ys, xs = np.where(alpha > 0.02)
    if len(xs) == 0:
        raise SystemExit(f"전경을 찾지 못했습니다: {src}")
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    rgba = rgba[y0:y1, x0:x1]
    ch, cw = rgba.shape[:2]

    # 7) 3:4 캔버스 가운데 배치 (아래쪽에 화분이 자연스럽게 닿도록 여백 최소)
    canvas = np.zeros((OUT_H, OUT_W, 4), np.uint8)
    scale = min(OUT_W / cw, OUT_H / ch)
    nw, nh = max(1, int(round(cw * scale))), max(1, int(round(ch * scale)))
    pil = Image.fromarray(rgba, "RGBA").resize((nw, nh), Image.LANCZOS)
    ox = (OUT_W - nw) // 2
    oy = (OUT_H - nh) // 2
    canvas[oy:oy + nh, ox:ox + nw] = np.array(pil)

    dst.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(canvas, "RGBA").save(dst, "WEBP", quality=92, method=6)
    return {
        "src": f"{w}x{h}", "crop": f"{cw}x{ch}", "out": f"{OUT_W}x{OUT_H}",
        "bytes": dst.stat().st_size,
        "opaque%": round(float((alpha > 0.5).mean() * 100), 1),
    }


def main() -> None:
    ids = sys.argv[1:] or PLANTS
    for pid in ids:
        src = ART / f"plant_{pid}_raw.png"
        dst = OUT / f"plant_{pid}.webp"
        if not src.exists():
            print(f"[skip] {pid}: {src} 없음")
            continue
        info = cutout(src, dst, strict=pid in PALE_PLANTS)
        print(f"[ok] {pid}: {info}")


if __name__ == "__main__":
    main()
