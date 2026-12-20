#!/usr/bin/env python3
"""GLASS TERRA — 온실 장식 4종 보태니컬 일러스트 배경 제거·WebP 변환 스크립트.

`images` 로 만든 `tools/art/deco_{slot}_raw.png` (순백 배경)에서 가장자리와 이어진
흰 배경만 flood-fill 로 제거하고, 외곽선을 부드럽게 안티앨리어싱한 뒤 슬롯별 비율
캔버스에 맞춰 잘라 `app/src/main/res/drawable-nodpi/deco_{slot}.webp` 로 저장한다.
(인물·미소녀 없음 — 정원 장식만. 식물(`plant_cutout.py`)과 같은 방식이되,
아이보리·유리·흰 꽃잎이 많아 안쪽 흰 구멍 제거는 하지 않고 가장자리 배경만 지운다.)

사용법:
    python3 tools/deco_cutout.py                 # 4종 전부
    python3 tools/deco_cutout.py bench arch ...  # 지정한 슬롯만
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

# 슬롯 id → 출력 캔버스 (가로, 세로) — GreenhouseDeco 의 슬롯 박스 비율에 맞춘다.
DECOS: dict[str, tuple[int, int]] = {
    "bench": (900, 600),      # 3:2 가로
    "fountain": (720, 660),   # 1.09:1
    "lantern": (480, 880),    # 0.545:1 세로
    "arch": (900, 840),       # 1.07:1
}

# 캔버스 가장자리 여백 비율(잘림 방지)
PAD = 0.025

# 물줄기·등불 고리 사이에 갇힌 순백 배경 구멍도 지우는 슬롯(꽃잎·아이보리 장식이 적은 것만).
# 흰 꽃이 많은 arch·bench 는 갇힌 구멍 제거를 끄고 가장자리 배경만 지운다.
HOLLOW = {"lantern", "fountain"}


def cutout(src: Path, dst: Path, out_w: int, out_h: int, hollow: bool = False) -> dict:
    bgr = cv2.imread(str(src), cv2.IMREAD_COLOR)
    if bgr is None:
        raise SystemExit(f"이미지를 읽을 수 없습니다: {src}")
    h, w = bgr.shape[:2]

    # 1) 모서리 4곳의 배경색 추정(흰색 계열)
    corners = np.array([bgr[2, 2], bgr[2, w - 3], bgr[h - 3, 2], bgr[h - 3, w - 3]], dtype=np.float32)
    bg = np.median(corners, axis=0)
    diff = np.abs(bgr.astype(np.float32) - bg[None, None, :]).max(axis=2)
    bright = bgr.astype(np.float32).min(axis=2)
    # 아이보리·연회색 장식이 배경으로 날아가지 않도록 '거의 순백'만 배경 후보로 본다.
    bg_like = ((diff <= 20.0) & (bright >= 238.0)).astype(np.uint8)

    # 2) 가장자리에서 이어진 배경만 flood-fill 로 확정 (장식 안쪽 흰 하이라이트 보호)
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
    bg_mask = bg_connected
    if hollow:
        # 등불 고리·물줄기 사이처럼 가두어진 순백 배경만 골라낸다(흰 꽃잎 보호를 위해 순백에 가까운 것만).
        sat = bgr.astype(np.float32).max(axis=2) - bright
        enclosed = ~bg_connected
        pure = enclosed & (bright >= 246.0) & (sat <= 9.0) & (diff <= 18.0)
        n_c, lab_c, st_c, _ = cv2.connectedComponentsWithStats(pure.astype(np.uint8), connectivity=8)
        sel = np.zeros((h, w), bool)
        for i in range(1, n_c):
            if st_c[i, cv2.CC_STAT_AREA] >= 260:
                sel |= lab_c == i
        grow = cv2.dilate(sel.astype(np.uint8), np.ones((5, 5), np.uint8)) > 0
        pocket = sel | (enclosed & grow & (bright >= 232.0) & (sat <= 24.0))
        bg_mask = bg_connected | pocket

    fg = (~bg_mask).astype(np.uint8) * 255

    # 3) 잡티 제거 — 큰 연결 성분만 남긴다(장식 한 덩어리, 아치 다리 같은 넓은 조각 포함)
    fg = cv2.morphologyEx(fg, cv2.MORPH_OPEN, np.ones((3, 3), np.uint8))
    num, labels, stats, _ = cv2.connectedComponentsWithStats(fg, connectivity=8)
    if num > 1:
        areas = stats[1:, cv2.CC_STAT_AREA]
        main = 1 + int(np.argmax(areas))
        keep = labels == main
        for i in range(1, num):
            if i != main and stats[i, cv2.CC_STAT_AREA] >= 700:
                keep |= labels == i
        fg = keep.astype(np.uint8) * 255

    # 4) 부드러운 알파 + 흰 테두리 색 번짐 제거
    fg = cv2.morphologyEx(fg, cv2.MORPH_CLOSE, np.ones((3, 3), np.uint8))
    dist_in = cv2.distanceTransform(fg, cv2.DIST_L2, 5)
    core = (dist_in >= 3.0)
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

    # 5) RGBA 조합 + 크롭
    rgba = np.dstack([rgb, alpha * 255.0]).astype(np.uint8)
    ys, xs = np.where(alpha > 0.02)
    if len(xs) == 0:
        raise SystemExit(f"전경을 찾지 못했습니다: {src}")
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    rgba = rgba[y0:y1, x0:x1]
    ch, cw = rgba.shape[:2]

    # 6) 슬롯 캔버스 가운데 배치 (비율 유지, 가장자리 여백 PAD)
    canvas = np.zeros((out_h, out_w, 4), np.uint8)
    scale = min(out_w * (1.0 - 2 * PAD) / cw, out_h * (1.0 - 2 * PAD) / ch)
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
    ids = sys.argv[1:] or list(DECOS.keys())
    for slot in ids:
        if slot not in DECOS:
            print(f"[skip] {slot}: 알 수 없는 슬롯")
            continue
        src = ART / f"deco_{slot}_raw.png"
        dst = OUT / f"deco_{slot}.webp"
        if not src.exists():
            print(f"[skip] {slot}: {src} 없음")
            continue
        out_w, out_h = DECOS[slot]
        info = cutout(src, dst, out_w, out_h, hollow=slot in HOLLOW)
        print(f"[ok] {slot}: {info}")


if __name__ == "__main__":
    main()
