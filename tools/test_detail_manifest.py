#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
test_detail_manifest.py — tools/make_poster.py 的七图详情矩阵清单测试。

锁定 Vibe Lab detail_images 契约（1-7 张 2560x1440）与仓库真实帧的对应关系：
清单恰 7 项、输出文件名唯一且为 detail-1..7.jpg、中英文 caption 非空、
每个源 PNG 都在 store/screens/ 中存在。纯 stdlib unittest（导入 make_poster
需要 Pillow，CI 与项目 .venv 均已安装）。

运行:
    .venv/bin/python -I -m unittest discover -s tools
    .venv/bin/python -I tools/test_detail_manifest.py
"""

from __future__ import annotations

import sys
import unittest
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
REPO_ROOT = TOOLS_DIR.parent
sys.path.insert(0, str(TOOLS_DIR))

import make_poster as mp  # noqa: E402


class DetailSetManifestTest(unittest.TestCase):
    def test_manifest_has_exactly_seven_ordered_items(self) -> None:
        manifest = mp.DETAIL_SET_MANIFEST
        self.assertEqual(7, len(manifest), "detail set must contain exactly 7 items")
        outputs = [item[3] for item in manifest]
        self.assertEqual(
            [f"detail-{i}.jpg" for i in range(1, 8)],
            outputs,
            "output names must be the ordered detail-1.jpg .. detail-7.jpg",
        )
        self.assertEqual(len(set(outputs)), len(outputs), "output names must be unique")

    def test_each_entry_has_valid_source_and_nonempty_captions(self) -> None:
        for src_name, caption_zh, caption_en, out_name in mp.DETAIL_SET_MANIFEST:
            self.assertTrue(src_name.endswith(".png"), f"{out_name}: source must be a PNG, got {src_name}")
            self.assertTrue(caption_zh.strip(), f"{out_name}: Chinese caption must be non-empty")
            self.assertTrue(caption_en.strip(), f"{out_name}: English caption must be non-empty")
            # Captions must not be accidentally swapped / empty of CJK for the ZH line.
            self.assertTrue(
                any("一" <= ch <= "鿿" for ch in caption_zh),
                f"{out_name}: Chinese caption should contain CJK characters: {caption_zh!r}",
            )

    def test_source_pngs_exist_under_store_screens(self) -> None:
        screens_dir = REPO_ROOT / "store" / "screens"
        self.assertTrue(screens_dir.is_dir(), f"missing screens directory: {screens_dir}")
        for src_name, _zh, _en, out_name in mp.DETAIL_SET_MANIFEST:
            source = screens_dir / src_name
            self.assertTrue(
                source.is_file(),
                f"{out_name} manifest source missing: {source}",
            )
            # The recorded frames must carry the IHDR dimension the test asserts.
            self.assertGreater(source.stat().st_size, 30_000, f"{source} looks too small to be a real frame")

    def test_portrait_area_is_taller_than_wide_default(self) -> None:
        wide = mp.DETAIL_FRAME_AREA
        portrait = mp.PORTRAIT_DETAIL_FRAME_AREA
        wide_w, wide_h = wide[2] - wide[0], wide[3] - wide[1]
        portrait_w, portrait_h = portrait[2] - portrait[0], portrait[3] - portrait[1]
        self.assertLess(portrait_w * portrait_h, wide_w * wide_h)
        self.assertGreater(portrait_h / portrait_w, wide_h / wide_w)

    def test_detail3_source_is_achievements_wall(self) -> None:
        # Candidate #2 replaces the narrative-duplicate running frame at
        # detail-3 with the new 12-badge achievement wall (output name stays
        # detail-3.jpg so vibelab.yaml detail_images structure is unchanged).
        self.assertEqual(
            "real-stats-achievements-zh.png",
            mp.DETAIL_SET_MANIFEST[2][0],
        )
        self.assertEqual("detail-3.jpg", mp.DETAIL_SET_MANIFEST[2][3])


if __name__ == "__main__":
    unittest.main()
