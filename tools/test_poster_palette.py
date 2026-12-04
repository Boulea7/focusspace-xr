#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
test_poster_palette.py — 海报/详情营销层色温与 JPEG 质量契约（Glass 报告
P1-5 / P2-17 / U3 营销色温半段的回归锁）。

锁定 tools/make_poster.py 的暖纸玻璃收敛：
  * 画框 2px 品牌蓝内边 alpha 由 60 降到 <= 32（新增
    FRAME_INNER_ACCENT_ALPHA 常量，rounded_frame 必须引用它），
    4px 白色反光边 (255,255,255,230) 保留；
  * 宽海报底部渐变停止色 BG_BOTTOM 向暖米收敛，B-R 色差 <= 12
    （旧冷蓝 (233,240,255) 的 B-R=22）；detail / square 背景停止色同步；
  * 同心装饰环 ACCENT alpha 降约一档；
  * JPEG 自适应导出起始质量 >= 92（保留 5MiB 下探循环）。

纯 stdlib unittest；导入 make_poster 需要 Pillow（CI 与项目 .venv 已装）。

运行（与 .github/workflows/ci.yml 的 tools 发现一致）:
    .venv/bin/python -I -m unittest discover -s tools
    .venv/bin/python -I tools/test_poster_palette.py
"""

from __future__ import annotations

import inspect
import sys
import unittest
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
REPO_ROOT = TOOLS_DIR.parent
sys.path.insert(0, str(TOOLS_DIR))

import make_poster as mp  # noqa: E402


class PosterPaletteTest(unittest.TestCase):
    def test_frame_inner_accent_alpha_is_soft_and_constant_used(self) -> None:
        alpha = mp.FRAME_INNER_ACCENT_ALPHA
        self.assertIsInstance(alpha, int)
        self.assertGreaterEqual(alpha, 0)
        self.assertLessEqual(
            alpha,
            32,
            f"frame inner blue edge alpha {alpha} still reads as a cold blue frame; "
            "the warm-paper pass requires <= 32",
        )
        source = (TOOLS_DIR / "make_poster.py").read_text(encoding="utf-8")
        self.assertIn(
            "outline=ACCENT + (FRAME_INNER_ACCENT_ALPHA,)",
            source,
            "rounded_frame must paint the 2px inner edge from FRAME_INNER_ACCENT_ALPHA",
        )
        # The 4px white reflective rim is the glass rule and must stay.
        self.assertIn("outline=(255, 255, 255, 230), width=4", source)
        # The old alpha-60 blue inner edge must be gone.
        self.assertNotIn("ACCENT + (60,)", source)

    def test_bg_bottom_warms_toward_paper(self) -> None:
        r, g, b = mp.BG_BOTTOM
        self.assertEqual((r, g, b), (238, 241, 250))
        self.assertLessEqual(
            b - r,
            12,
            f"BG_BOTTOM B-R chroma {b - r} > 12; old cold blue was (233,240,255) with B-R=22",
        )
        # Brand accent stays the focus blue (the temperature pass must not
        # retune the brand constant).
        self.assertEqual(mp.ACCENT, (46, 91, 255))

    def test_detail_and_square_background_stops_warmed(self) -> None:
        self.assertEqual(mp.DETAIL_BG_BOTTOM, (233, 238, 248))
        self.assertEqual(mp.SQUARE_BG_BOTTOM, (233, 238, 248))
        source = (TOOLS_DIR / "make_poster.py").read_text(encoding="utf-8")
        # Old cold stops must not remain at the detail / square canvases.
        self.assertNotIn("(228, 238, 255)", source)
        self.assertNotIn("(226, 237, 255)", source)
        self.assertNotIn("(233, 240, 255)", source)

    def test_decorative_rings_softened_one_notch(self) -> None:
        alphas = [alpha for _radius, alpha, _width in mp.DECORATIVE_RINGS]
        self.assertEqual(alphas, [19, 25, 16])
        # Every ring is softer than the loudest old level (34).
        self.assertLess(max(alphas), 34)
        source = inspect.getsource(mp.decorative_rings)
        self.assertIn("DECORATIVE_RINGS", source)

    def test_jpeg_start_quality_at_least_92_with_downstep_loop(self) -> None:
        self.assertGreaterEqual(mp.JPEG_START_QUALITY, 92)
        self.assertEqual(mp.MAX_JPG_BYTES, 5 * 1024 * 1024)
        source = inspect.getsource(mp.save_jpg_limited)
        self.assertIn("quality = JPEG_START_QUALITY", source)
        # The 5 MiB adaptive down-step loop must be preserved.
        self.assertIn("while quality >= 55", source)
        self.assertIn("quality -= 5", source)
        # Callers still route every export through the 5 MiB ceiling.
        module_source = (TOOLS_DIR / "make_poster.py").read_text(encoding="utf-8")
        self.assertIn("save_jpg_limited(detail, out_path, MAX_JPG_BYTES)", module_source)
        self.assertIn("save_jpg_limited(image, path, MAX_JPG_BYTES)", module_source)


if __name__ == "__main__":
    unittest.main()
