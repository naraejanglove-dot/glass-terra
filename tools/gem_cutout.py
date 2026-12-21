#!/usr/bin/env python3
"""GLASS TERRA — v15 보석 타일 에셋 배경 제거·WebP 변환 스크립트.

`images` 로 만든 `tools/art/gem_{color}_raw.png` (순백 배경, pointy-top 육각 보석)에서
가장자리와 이어진 흰 배경만 flood-fill 로 지우고, 외곽선을 부드럽게 안티앨리언싱한 뒤
정사각 512x512 RGBA 캔버스 가운데에 맞춰 `app/src/main/res/drawable-nodpi/gem_{color}.webp`
로 저장한다. (`deco_cutout.py` 와 같은 흰 배경 제거 방식 — 보석 안쪽 흰 하이라이트는 보존.)

사용법:
    python3 tools/gem_cutout.py                 # 5종 전부
    python3 tools/gem_cutout.py coral mint ...  # 지정한 것만
"""
from __future__ import annotations

import sys
from pathlib import Path

import cv2
import numpy as np
from PIL import Image, ImageEnhance

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "tools" / "art"
OUT = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"

# 보석 id → (출력 파일명, 프리즘처럼 채도를 살짝 올릴지)
GEMS: dict[str, dict] = {
    "coral": {"out": "gem_coral.webp", "sat": 1.05},
    "mint": {"out": "gem_mint.webp", "sat": 1.05},
    "blue": {"out": "gem_blue.webp", "sat": 1.05},
    "gold": {"out": "gem_gold.webp", "sat": 1.05},
    # 프리즘 원본은 파스텔 톤이라 어두운 보드 위에서도 또렷하도록 채도를 조금 올린다.
    "prism": {"out": "gem_prism.webp", "sat": 1.28},
}

OUT_SIZE = 512
PAD = 0.012  # 캔버스 가장자리 여백(잘림 방지)


def cutout(src: Path, dst: Path, sat: float = 1.0) -> dict:
    bgr = cv2.imread(str(src), cv2.IMREAD_COLOR)
    if bgr is None:
        raise SystemExit(f"이미지를 읽을 수 없습니다: {src}")
    h, w = bgr.shape[:2]

    # 1) 모서리 4곳의 배경색 추정(순백)
    corners = np.array([bgr[2, 2], bgr[2, w - 3], bgr[h - 3, 2], bgr[h - 3, w - 3]], dtype=np.float32)
    bg = np.median(corners, axis=0)
    diff = np.abs(bgr.astype(np.float32) - bg[None, None, :]).max(axis=2)
    bright = bgr.astype(np.float32).min(axis=2)
    bg_like = ((diff <= 24.0) & (bright >= 234.0)).astype(np.uint8)

    # 2) 가장자리에서 이어진 배경만 flood-fill 로 확정 (보석 안쪽 흰 하이라이트 보호)
    flood_mask = np.zeros((h + 2, w + 2), np.uint8)
    work = bg_like.copy()
    for x in range(0, w, 3):
        for sx, sy in ((x, 0), (x, h - 1)):
            if work[sy, sx] == 1:
                cv2.floodFill(work, flood_mask, (sx, sy), 2)
    for y in range(0, h, 3):
        for sx, sy in ((0, y), (w - 1, y)):
            if work[sy, sx] == 1:
                cv2.floodFill(work, flood_mask, (sx, sy), 2)
    bg_mask = work == 2
    fg = (~bg_mask).astype(np.uint8) * 255

    # 3) 잡티 제거 — 가장 큰 연결 성분(보석 한 덩어리)만 남긴다
    fg = cv2.morphologyEx(fg, cv2.MORPH_OPEN, np.ones((3, 3), np.uint8))
    num, labels, stats, _ = cv2.connectedComponentsWithStats(fg, connectivity=8)
    if num > 1:
        areas = stats[1:, cv2.CC_STAT_AREA]
        main = 1 + int(np.argmax(areas))
        fg = (labels == main).astype(np.uint8) * 255
    fg = cv2.morphologyEx(fg, cv2.MORPH_CLOSE, np.ones((3, 3), np.uint8))

    # 4) 부드러운 알파 + 흰 배경 번짐 제거(가장자리 색을 안쪽 색으로 채움)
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

    # 5) RGBA 조합 + 채도 보정 + 크롭
    rgba = np.dstack([rgb, alpha * 255.0]).astype(np.uint8)
    ys, xs = np.where(alpha > 0.02)
    if len(xs) == 0:
        raise SystemExit(f"전경을 찾지 못했습니다: {src}")
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    rgba = rgba[y0:y1, x0:x1]
    ch, cw = rgba.shape[:2]
    pil = Image.fromarray(rgba, "RGBA")
    if abs(sat - 1.0) > 0.001:
        # 알파를 유지한 채 RGB 만 채도 보정한다.
        r, g, b, a = pil.split()
        rgba_rgb = Image.merge("RGB", (r, g, b))
        rgba_rgb = ImageEnhance.Color(rgba_rgb).enhance(sat)
        r2, g2, b2 = rgba_rgb.split()
        pil = Image.merge("RGBA", (r2, g2, b2, a))

    # 6) 정사각 캔버스 가운데 배치 (비율 유지, 가장자리 여백 PAD)
    canvas = Image.new("RGBA", (OUT_SIZE, OUT_SIZE), (0, 0, 0, 0))
    scale = min(OUT_SIZE * (1.0 - 2 * PAD) / cw, OUT_SIZE * (1.0 - 2 * PAD) / ch)
    nw, nh = max(1, int(round(cw * scale))), max(1, int(round(ch * scale)))
    pil = pil.resize((nw, nh), Image.LANCZOS)
    canvas.alpha_composite(pil, ((OUT_SIZE - nw) // 2, (OUT_SIZE - nh) // 2))

    dst.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(dst, "WEBP", quality=92, method=6)
    return {
        "src": f"{w}x{h}", "crop": f"{cw}x{ch}", "out": f"{OUT_SIZE}x{OUT_SIZE}",
        "bytes": dst.stat().st_size,
        "opaque%": round(float((alpha > 0.5).mean() * 100), 1),
    }


def main() -> None:
    ids = sys.argv[1:] or list(GEMS.keys())
    for gid in ids:
        if gid not in GEMS:
            print(f"[skip] {gid}: 알 수 없는 보석")
            continue
        spec = GEMS[gid]
        src = ART / f"gem_{gid}_raw.png"
        dst = OUT / spec["out"]
        if not src.exists():
            print(f"[skip] {gid}: {src} 없음")
            continue
        info = cutout(src, dst, sat=spec["sat"])
        print(f"[ok] {gid}: {info}")


if __name__ == "__main__":
    main()
