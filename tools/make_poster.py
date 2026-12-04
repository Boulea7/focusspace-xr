#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""FocusSpace store-material pipeline (PICO Vibe Lab / Space Program).

Produces the three required marketing images from one run (no network, no Node,
bundled SIL-OFL Noto Sans SC):

  store/poster-2560x1440.jpg        required wide poster, exact 2560x1440 JPG <= 5 MiB
  store/detail-1.jpg                required detail image, exact 2560x1440 JPG <= 5 MiB
  store/square-poster-1024.jpg      Space Program square poster, 1024x1024 JPG <= 5 MiB

Pass a real headset screenshot with --screenshot (any size). The glass frame is
aspect-matched to the capture (``aspect_fit_box``) before the rounded mask is
painted, so the screenshot is scaled at its full ratio and every interface edge
- the app title bar and the bottom action buttons - stays visible; the final
cover fit then crops nothing meaningful. Without --screenshot the script renders
a FocusSpace-branded mock of the W1 focus desk (timer ring + original warm-wood
woodfish + five-track soundscape) and the W2 statistics window (four tiles,
7-day chart, month calendar, recent records). The mock is a script-rendered
brand placeholder; the shipped store art is generated from the real JVM-rendered
Compose frames under store/screens/.

Requirements: Pillow. Run with the project venv, e.g.
  .venv/bin/python -I tools/make_poster.py \
      --title "专注舱" --title-en "FocusSpace" \
      --subtitle "番茄钟 + 五轨白噪音 + 原创电子木鱼，空间专注舱"
"""

from __future__ import annotations

import argparse
import io
import math
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter, ImageFont
except ImportError:  # pragma: no cover - helpful message for creators
    sys.stderr.write(
        "ERROR: Pillow is required by tools/make_poster.py.\n"
        "Recommended: python3 -m venv .venv && .venv/bin/pip install pillow\n"
        "then run .venv/bin/python -I tools/make_poster.py\n"
    )
    raise SystemExit(2)

W, H = 2560, 1440
SQUARE = 1024
MAX_JPG_BYTES = 5 * 1024 * 1024
# Adaptive JPEG export starts at this quality and steps down by 5 until the
# 5 MiB ceiling is met (save_jpg_limited). The marketing-temperature pass
# raised the floor from 90 to 92 so the re-encoded store art keeps cleaner
# gradients / text edges.
JPEG_START_QUALITY = 92

# Default detail frame area (wide 16:9-ish captures): title block above, the
# glass frame occupies (80,290)-(2480,1360) and aspect_fit never crops edges.
DETAIL_FRAME_AREA: tuple[int, int, int, int] = (80, 290, 2480, 1360)
# Portrait W2 stats capture is 1440x1640 (~0.878 ratio); a tall central area
# keeps the four KPI tiles and the 7-day chart large enough to read.
PORTRAIT_DETAIL_FRAME_AREA: tuple[int, int, int, int] = (760, 280, 1800, 1380)

# Ordered seven-image store detail matrix (Vibe Lab allows 1-7 images, each
# exactly 2560x1440 JPG <= 5 MiB). Each entry is
#   (source PNG under store/screens/, Chinese caption, English caption, output JPG)
# The narrative runs hook art -> dual-column first screen -> achievement wall
# (28-day growth path) -> W2 KPIs/chart -> calendar -> breathing -> soundscape.
DETAIL_SET_MANIFEST: list[tuple[str, str, str, str]] = [
    (
        "real-desk-fish-strike-zh.png",
        "电子木鱼 · 注视捏合即敲击",
        "Original warm-wood woodfish",
        "detail-1.jpg",
    ),
    (
        "real-desk-overview-zh.png",
        "首屏双栏 · 计时环与木鱼同框",
        "Dual-console first screen: ring and woodfish",
        "detail-2.jpg",
    ),
    (
        "real-stats-achievements-zh.png",
        "成就徽章墙 · 28 天成长线",
        "Achievement wall: a 28-day growth path",
        "detail-3.jpg",
    ),
    (
        "real-stats-top-zh.png",
        "W2 统计 · 四大数字与近 7 日图",
        "Stats window: KPIs and 7-day chart",
        "detail-4.jpg",
    ),
    (
        "real-stats-week-zh.png",
        "月历打卡 · 成就墙初览",
        "Month calendar with the achievement wall",
        "detail-5.jpg",
    ),
    (
        "real-break-breath-zh.png",
        "休息呼吸引导 · 方块 4-4-4-4",
        "Break breathing guide",
        "detail-6.jpg",
    ),
    (
        "real-soundscape-mix-zh.png",
        "五轨声景混音 · 独立开关与音量",
        "Five-channel soundscape mixer",
        "detail-7.jpg",
    ),
]

# Documented fallback for the dual-column overview source if a checkout has
# not re-rendered the new frame yet.
DETAIL_SOURCE_FALLBACK: dict[str, str] = {
    "real-desk-overview-zh.png": "real-desk-running-zh.png",
}

# FocusSpace tokens (warm ink / focus blue / warm wood / semantic).
INK = (35, 32, 26)          # TextPrimary #23201A
INK_SECONDARY = (76, 70, 60)  # TextSecondary #4C463C
INK_MUTED = (107, 99, 84)    # TextMuted #6B6354
ACCENT = (46, 91, 255)       # #2E5BFF
ACCENT_DEEP = (31, 71, 214)  # #1F47D6
ACCENT_SOFT = (232, 238, 255)
WHITE = (255, 255, 255)
BG_TOP = (252, 250, 245)    # warm milk white
# Warm-paper convergence pass (Glass v1 marketing temperature): the bottom
# gradient stop is desaturated away from the old cold focus-blue
# (233,240,255, B-R=22) toward warm milk (B-R=12).
BG_BOTTOM = (238, 241, 250)  # warm pale paper blue
# The 2 px brand-blue inner edge of the screenshot frame is kept as a faint
# glass accent instead of the old alpha-60 blue line that read as a cold frame.
FRAME_INNER_ACCENT_ALPHA = 28
# Softened concentric decorative rings: (radius, ACCENT alpha, stroke width).
# Alpha levels stepped down roughly one notch (the 0.55 -> 0.4 multiplier
# step) so the rings frame the screenshot without competing with it.
DECORATIVE_RINGS: tuple[tuple[int, int, int], ...] = (
    (760, 19, 6),
    (620, 25, 4),
    (480, 16, 3),
)
# Detail / square canvas bottom stops share the warmed paper temperature.
DETAIL_BG_BOTTOM = (233, 238, 248)
SQUARE_BG_BOTTOM = (233, 238, 248)
GLASS = (255, 253, 248)
HAIRLINE = (226, 220, 208)
WOOD_LIGHT = (217, 160, 102)
WOOD_MAIN = (201, 138, 75)
WOOD_DARK = (143, 94, 51)
WOOD_DEEP = (110, 69, 37)
WOOD_SLIT = (94, 58, 30)
GOLD = (232, 169, 78)
SUCCESS_INK = (47, 107, 69)
SUCCESS_SOFT = (227, 242, 232)
DANGER_INK = (150, 57, 47)
DANGER_SOFT = (247, 231, 227)
TRACK = (214, 216, 224)


# --------------------------------------------------------------------------- #
# Fonts and text
# --------------------------------------------------------------------------- #

def load_font(size: int, weight: int = 700, font_path: Path | None = None) -> ImageFont.FreeTypeFont:
    candidates = []
    if font_path is not None:
        candidates.append(font_path)
    root = Path(__file__).resolve().parent.parent
    candidates.append(root / "tools/fonts/NotoSansSC-VF.ttf")
    candidates.extend(
        [
            Path("/System/Library/Fonts/PingFang.ttc"),
            Path("/System/Library/Fonts/Hiragino Sans GB.ttc"),
            Path("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"),
            Path("/usr/share/fonts/truetype/noto/NotoSansSC-Regular.ttf"),
        ]
    )
    for path in candidates:
        try:
            font = ImageFont.truetype(str(path), size)
            try:
                font.set_variation_by_axes([weight])
            except Exception:
                try:
                    font.set_variation_by_name("Bold" if weight >= 600 else "Regular")
                except Exception:
                    pass
            return font
        except Exception:
            continue
    return ImageFont.load_default()


def text_width(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.ImageFont) -> float:
    box = draw.textbbox((0, 0), text, font=font)
    return box[2] - box[0]


def draw_centered(
    draw: ImageDraw.ImageDraw,
    text: str,
    font: ImageFont.ImageFont,
    cx: float,
    top_y: float,
    fill: tuple[int, int, int],
) -> None:
    w = text_width(draw, text, font)
    draw.text((cx - w / 2, top_y), text, font=font, fill=fill)


def _tokenize(text: str) -> list[tuple[str, str]]:
    """Split text into CJK characters, Latin words, whitespace and newlines."""
    tokens: list[tuple[str, str]] = []
    i = 0
    while i < len(text):
        ch = text[i]
        if ch == "\n":
            tokens.append(("nl", ch))
            i += 1
        elif ch.isspace():
            j = i
            while j < len(text) and text[j].isspace():
                j += 1
            tokens.append(("space", text[i:j]))
            i = j
        elif ord(ch) > 0x2E7F:  # CJK ideographs and full-width punctuation
            tokens.append(("cjk", ch))
            i += 1
        else:
            j = i
            while j < len(text) and not text[j].isspace() and ord(text[j]) <= 0x2E7F:
                j += 1
            tokens.append(("word", text[i:j]))
            i = j
    return tokens


def wrap_cjk(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.ImageFont, max_width: int) -> list[str]:
    """Greedy wrap that breaks CJK per character but keeps Latin words intact."""
    lines: list[str] = []
    current = ""
    for kind, token in _tokenize(text):
        if kind == "nl":
            lines.append(current.rstrip())
            current = ""
            continue
        if kind == "space":
            if current and not current.endswith(" "):
                current += " "
            continue
        candidate = current + token
        if text_width(draw, candidate, font) <= max_width or not current.strip():
            current = candidate
        else:
            lines.append(current.rstrip())
            current = token
    if current.strip():
        lines.append(current.rstrip())
    return lines


def draw_text_block(
    draw: ImageDraw.ImageDraw,
    text: str,
    xy: tuple[int, int],
    font: ImageFont.ImageFont,
    fill: tuple[int, int, int],
    max_width: int | None = None,
    line_gap: int = 12,
) -> int:
    x, y = xy
    if max_width is None:
        draw.text((x, y), text, font=font, fill=fill)
        return y + font.size
    lines = wrap_cjk(draw, text, font, max_width)
    for line in lines:
        draw.text((x, y), line, font=font, fill=fill)
        y += font.size + line_gap
    return y - line_gap


def rounded_pill(
    draw: ImageDraw.ImageDraw,
    xy: tuple[int, int, int, int],
    fill: tuple[int, int, int, int] | None,
    outline: tuple[int, int, int, int] | None = None,
    width: int = 2,
    radius: int | None = None,
) -> None:
    x0, y0, x1, y1 = xy
    r = radius if radius is not None else (y1 - y0) // 2
    draw.rounded_rectangle(xy, radius=r, fill=fill, outline=outline, width=width)


# --------------------------------------------------------------------------- #
# Backgrounds and frames
# --------------------------------------------------------------------------- #

def gradient_bg(size: tuple[int, int], top=BG_TOP, bottom=BG_BOTTOM) -> Image.Image:
    w, h = size
    column = Image.new("RGB", (1, h))
    px = column.load()
    for y in range(h):
        t = y / max(1, h - 1)
        px[0, y] = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))  # type: ignore
    return column.resize((w, h), Image.Resampling.BILINEAR)


def add_glows(canvas: Image.Image) -> None:
    w, h = canvas.size
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.ellipse((-w * 0.18, -h * 0.28, w * 0.5, h * 0.55), fill=ACCENT + (34,))
    d.ellipse((w * 0.62, h * 0.55, w * 1.2, h * 1.25), fill=(124, 108, 255, 36))
    # Warm wood-gold glow tying the poster to the wooden-fish hero.
    d.ellipse((w * 0.30, h * 0.42, w * 0.82, h * 1.15), fill=GOLD + (30,))
    d.ellipse((w * 0.35, -h * 0.2, w * 0.9, h * 0.35), fill=(120, 190, 255, 28))
    layer = layer.filter(ImageFilter.GaussianBlur(120))
    canvas.alpha_composite(layer)


def decorative_rings(canvas: Image.Image, box: tuple[int, int, int, int]) -> None:
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x0, y0, x1, y1 = box
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    for r, alpha, width in DECORATIVE_RINGS:
        d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=ACCENT + (alpha,), width=width)
    canvas.alpha_composite(layer)


def cover_fit(image: Image.Image, box_w: int, box_h: int) -> Image.Image:
    """Scale image to cover box, center-crop to exact box size."""
    src_w, src_h = image.size
    scale = max(box_w / src_w, box_h / src_h)
    new_w, new_h = max(1, round(src_w * scale)), max(1, round(src_h * scale))
    resized = image.resize((new_w, new_h), Image.Resampling.LANCZOS)
    left = (new_w - box_w) // 2
    top = (new_h - box_h) // 2
    return resized.crop((left, top, left + box_w, top + box_h))


def aspect_fit_box(
    area: tuple[int, int, int, int], image_size: tuple[int, int]
) -> tuple[int, int, int, int]:
    """Largest box inside ``area`` with the same aspect ratio as the image.

    Real Compose captures are ~16:9 (the stats frame is portrait). Matching the
    frame to the capture means ``rounded_frame``'s cover fit does not crop the
    interface edges (title bar, bottom action rail).
    """
    ax0, ay0, ax1, ay1 = area
    aw, ah = ax1 - ax0, ay1 - ay0
    iw, ih = image_size
    image_ar = iw / max(1, ih)
    area_ar = aw / max(1, ah)
    if area_ar > image_ar:
        fh = ah
        fw = round(fh * image_ar)
    else:
        fw = aw
        fh = round(fw / image_ar)
    x0 = ax0 + (aw - fw) // 2
    y0 = ay0 + (ah - fh) // 2
    return (x0, y0, x0 + fw, y0 + fh)


def rounded_frame(
    canvas: Image.Image,
    content: Image.Image,
    box: tuple[int, int, int, int],
    radius: int,
    shadow: bool = True,
    border: bool = True,
) -> None:
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    if shadow:
        shadow_layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(shadow_layer)
        sd.rounded_rectangle((x0, y0 + 26, x1, y1 + 26), radius=radius, fill=(31, 36, 48, 90))
        shadow_layer = shadow_layer.filter(ImageFilter.GaussianBlur(34))
        canvas.alpha_composite(shadow_layer)
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w, h), radius=radius, fill=255)
    fitted = cover_fit(content.convert("RGBA"), w, h)
    canvas.paste(fitted, (x0, y0), mask)
    if border:
        bd = ImageDraw.Draw(canvas)
        bd.rounded_rectangle(box, radius=radius, outline=(255, 255, 255, 230), width=4)
        bd.rounded_rectangle(
            (x0 + 3, y0 + 3, x1 - 3, y1 - 3),
            radius=radius - 3,
            outline=ACCENT + (FRAME_INNER_ACCENT_ALPHA,),
            width=2,
        )


# --------------------------------------------------------------------------- #
# FocusSpace-branded UI mock (W1 desk + W2 stats)
# --------------------------------------------------------------------------- #

def _paste_ellipse_gradient(
    canvas: Image.Image,
    box: tuple[int, int, int, int],
    top: tuple[int, int, int],
    bottom: tuple[int, int, int],
) -> None:
    x0, y0, x1, y1 = box
    w, h = max(1, x1 - x0), max(1, y1 - y0)
    grad = gradient_bg((w, h), top, bottom).convert("RGBA")
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, w, h), fill=255)
    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    layer.paste(grad, (0, 0), mask)
    canvas.alpha_composite(layer, (x0, y0))


def _draw_woodfish(
    canvas: Image.Image,
    cx: float,
    cy: float,
    w: float,
    h: float,
    s: float,
) -> None:
    """Compact original warm-wood fish matching the in-app Canvas mark."""
    x0, y0 = cx - w / 2, cy - h / 2
    _paste_ellipse_gradient(canvas, (int(x0), int(y0), int(x0 + w), int(y0 + h)), WOOD_LIGHT, WOOD_DARK)
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    # Grain arcs.
    for i in range(1, 5):
        inset = w * (0.10 + i * 0.075)
        abox = (
            x0 + inset * 0.5,
            y0 + h * (0.10 + i * 0.05),
            x0 + inset * 0.5 + w - inset,
            y0 + h * (0.10 + i * 0.05) + h * (0.80 - i * 0.08),
        )
        d.arc(abox, start=205, end=335, fill=WOOD_DEEP + (70,), width=max(2, int(w * 0.012 * s)))
    # Upper-left highlight.
    d.arc(
        (x0 + w * 0.10, y0 + h * 0.08, x0 + w * 0.90, y0 + h * 0.70),
        start=205,
        end=315,
        fill=(255, 255, 255, 120),
        width=max(3, int(w * 0.03 * s)),
    )
    # Mouth slit with round caps + end notches.
    slit_y = cy + h * 0.16
    sx0, sx1 = cx - w * 0.30, cx + w * 0.30
    sy1 = slit_y - h * 0.02
    sw = max(5, int(w * 0.06 * s))
    d.line((sx0, slit_y, sx1, sy1), fill=WOOD_SLIT + (255,), width=sw)
    for px, py in ((sx0, slit_y), (sx1, sy1)):
        r = sw / 2
        d.ellipse((px - r, py - r, px + r, py + r), fill=WOOD_SLIT + (255,))
        nr = max(3, int(w * 0.022 * s))
        d.ellipse((px - nr, py - nr, px + nr, py + nr), fill=WOOD_DEEP + (130,))
    canvas.alpha_composite(layer)


def render_focusspace_mock(w: int, h: int, font_path: Path | None = None) -> Image.Image:
    """High-fidelity brand mock of the FocusSpace W1 desk + W2 stats window."""
    img = gradient_bg((w, h), (252, 250, 245), (240, 242, 250)).convert("RGBA")
    d = ImageDraw.Draw(img)
    s = h / 900.0

    def S(v: float) -> int:
        return int(round(v * s))

    def F(size: int, weight: int = 700) -> ImageFont.FreeTypeFont:
        return load_font(max(10, int(round(size * s))), weight, font_path)

    p = S(34)

    def glass_card(box, radius, fill=GLASS + (255,), outline=HAIRLINE + (255,), width=2, shadow=True):
        x0, y0, x1, y1 = box
        if shadow:
            sh = Image.new("RGBA", img.size, (0, 0, 0, 0))
            sd = ImageDraw.Draw(sh)
            sd.rounded_rectangle(
                (x0, y0 + S(16), x1, y1 + S(16)), radius=radius, fill=(60, 48, 32, 60)
            )
            sh = sh.filter(ImageFilter.GaussianBlur(S(20)))
            img.alpha_composite(sh)
        d.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=max(1, S(width)))

    # ---- Window frames ----
    main_box = (p, p, int(w * 0.632), h - p)
    stats_box = (int(w * 0.672), p + S(44), w - p, h - p - S(44))
    glass_card(main_box, S(30), fill=(252, 250, 245, 255), outline=(228, 222, 210, 255))
    glass_card(stats_box, S(28), fill=(252, 250, 245, 255), outline=ACCENT + (120,), width=3)

    mx0, my0, mx1, my1 = main_box
    ip = S(34)
    inner_x = mx0 + ip
    inner_w = mx1 - mx0 - 2 * ip

    # ---- W1 top bar: brand mark + wordmark + stats/language/settings ----
    top_y = my0 + S(30)
    _draw_woodfish(img, inner_x + S(24), top_y + S(18), S(48), S(40), s)
    d.text((inner_x + S(66), top_y - S(14)), "FocusSpace 专注舱", font=F(30, 700), fill=INK)

    gear_box = (mx1 - ip - S(52), top_y - S(8), mx1 - ip, top_y + S(44))
    d.ellipse(gear_box, fill=(255, 255, 255, 235), outline=HAIRLINE + (255,), width=max(1, S(2)))
    # Primitive gear glyph (no emoji / font glyph dependency).
    gcx, gcy = (gear_box[0] + gear_box[2]) / 2, (gear_box[1] + gear_box[3]) / 2
    gr = S(13)
    for k in range(8):
        ang = math.pi * k / 4
        x0 = gcx + math.cos(ang) * gr * 0.7
        y0 = gcy + math.sin(ang) * gr * 0.7
        x1 = gcx + math.cos(ang) * gr * 1.15
        y1 = gcy + math.sin(ang) * gr * 1.15
        d.line((x0, y0, x1, y1), fill=INK, width=max(2, S(3)))
    d.ellipse((gcx - gr * 0.62, gcy - gr * 0.62, gcx + gr * 0.62, gcy + gr * 0.62),
              outline=INK, width=max(2, S(3)))
    d.ellipse((gcx - gr * 0.22, gcy - gr * 0.22, gcx + gr * 0.22, gcy + gr * 0.22), fill=INK)
    lang_box = (gear_box[0] - S(12) - S(66), top_y - S(8), gear_box[0] - S(12), top_y + S(44))
    rounded_pill(d, lang_box, fill=ACCENT + (255,), radius=S(26))
    draw_centered(d, "EN", F(24, 700), (lang_box[0] + lang_box[2]) / 2, lang_box[1] + S(8), WHITE)
    stats_btn = (lang_box[0] - S(12) - S(104), top_y - S(8), lang_box[0] - S(12), top_y + S(44))
    rounded_pill(d, stats_btn, fill=(255, 255, 255, 235), outline=HAIRLINE + (255,), width=max(1, S(2)), radius=S(26))
    draw_centered(d, "统计", F(24, 600), (stats_btn[0] + stats_btn[2]) / 2, stats_btn[1] + S(8), INK)

    # ---- Timer ring ----
    cxr = (mx0 + mx1) // 2
    cyr = my0 + S(176)
    rr = S(84)
    d.ellipse((cxr - rr, cyr - rr, cxr + rr, cyr + rr), outline=(224, 228, 238, 255), width=S(12))
    d.arc((cxr - rr, cyr - rr, cxr + rr, cyr + rr), start=-90, end=200, fill=ACCENT, width=S(12))
    draw_centered(d, "24:59", F(52, 700), cxr, cyr - S(34), INK)
    draw_centered(d, "专注中", F(18, 600), cxr, cyr + S(24), INK_SECONDARY)

    # ---- Woodfish card ----
    wf_box = (inner_x, my0 + S(296), mx1 - ip, my0 + S(466))
    glass_card(wf_box, S(22))
    wf_cx = wf_box[0] + S(128)
    wf_cy = (wf_box[1] + wf_box[3]) // 2 + S(4)
    _draw_woodfish(img, wf_cx, wf_cy, S(214), S(152), s)
    d.text((wf_cx + S(70), wf_box[1] + S(12)), "+1", font=F(30, 700), fill=WOOD_DEEP)
    tx = wf_box[0] + S(252)
    d.text((tx, wf_box[1] + S(30)), "今日 36 击", font=F(34, 700), fill=INK)
    combo_box = (tx, wf_box[1] + S(88), tx + S(150), wf_box[1] + S(132))
    rounded_pill(d, combo_box, fill=GOLD + (64,), radius=S(22))
    draw_centered(d, "连击 x5", F(21, 700), (combo_box[0] + combo_box[2]) / 2, combo_box[1] + S(8), WOOD_DEEP)
    d.text((tx, wf_box[1] + S(146)), "注视木鱼 · 捏合敲击", font=F(19, 400), fill=INK_MUTED)

    # ---- Soundscape card (five rows) ----
    ss_box = (inner_x, my0 + S(478), mx1 - ip, my0 + S(738))
    glass_card(ss_box, S(22))
    ss_pad = S(22)
    d.text((ss_box[0] + ss_pad, ss_box[1] + S(14)), "声景混音 · Soundscape", font=F(22, 600), fill=INK_SECONDARY)
    channels = [("雨", 0.40, True), ("林鸟", 0.50, True), ("风", 0.50, False),
                ("白噪", 0.50, False), ("棕噪", 0.50, False)]
    row_y0 = ss_box[1] + S(52)
    pitch = S(42)
    track_x0 = ss_box[0] + ss_pad + S(150)
    track_x1 = ss_box[2] - ss_pad - S(56)
    for i, (name, vol, on) in enumerate(channels):
        ry = row_y0 + i * pitch
        glyph_c = (ss_box[0] + ss_pad + S(12), ry + S(12))
        d.ellipse(
            (glyph_c[0] - S(11), glyph_c[1] - S(11), glyph_c[0] + S(11), glyph_c[1] + S(11)),
            fill=(ACCENT if on else INK_MUTED) + (255,),
        )
        d.text((ss_box[0] + ss_pad + S(38), ry + S(2)), name, font=F(20, 500), fill=INK)
        ty = ry + S(10)
        d.rounded_rectangle((track_x0, ty, track_x1, ty + S(7)), radius=S(4), fill=TRACK + (255,))
        fill_x = track_x0 + int((track_x1 - track_x0) * vol)
        d.rounded_rectangle((track_x0, ty, fill_x, ty + S(7)), radius=S(4),
                            fill=(ACCENT if on else INK_MUTED) + (255,))
        kx = fill_x
        d.ellipse((kx - S(11), ty - S(6), kx + S(11), ty + S(17)), fill=WHITE,
                  outline=(ACCENT if on else INK_MUTED) + (255,), width=max(1, S(2)))
        d.text((ss_box[2] - ss_pad - S(48), ry + S(2)), f"{int(vol * 100)}%",
               font=F(17, 600), fill=ACCENT_DEEP if on else INK_MUTED)

    # ---- Bottom CTA bar ----
    cta_y = my0 + S(756)
    cta_h = S(62)
    primary = (inner_x, cta_y, inner_x + int(inner_w * 0.62), cta_y + cta_h)
    rounded_pill(d, primary, fill=ACCENT + (255,), radius=cta_h // 2)
    draw_centered(d, "开始专注", F(26, 700), (primary[0] + primary[2]) / 2, cta_y + S(15), WHITE)
    end_btn = (mx1 - ip - S(150), cta_y, mx1 - ip, cta_y + cta_h)
    rounded_pill(d, end_btn, fill=DANGER_SOFT + (255,), radius=cta_h // 2)
    draw_centered(d, "结束", F(26, 600), (end_btn[0] + end_btn[2]) / 2, cta_y + S(15), DANGER_INK)

    # ---- W2 statistics window ----
    cx0, cy0, cx1, cy1 = stats_box
    cip = S(26)
    cw = cx1 - cx0
    d.text((cx0 + cip, cy0 + S(26)), "专注统计", font=F(38, 700), fill=INK)
    d.text((cx0 + cip, cy0 + S(82)), "Focus statistics · 实时同步", font=F(19, 600), fill=INK_MUTED)

    tiles = [("128", "今日分钟", ACCENT_DEEP), ("6", "今日番茄", SUCCESS_INK),
             ("12", "连续天数", WOOD_DARK), ("342", "木鱼击数", WOOD_DEEP)]
    tile_top = cy0 + S(112)
    tile_w = (cw - 2 * cip - S(14)) // 2
    tile_h = S(84)
    for i, (value, label, color) in enumerate(tiles):
        col = i % 2
        row = i // 2
        tx0 = cx0 + cip + col * (tile_w + S(14))
        ty0 = tile_top + row * (tile_h + S(14))
        glass_card((tx0, ty0, tx0 + tile_w, ty0 + tile_h), S(18), shadow=False)
        draw_centered(d, value, F(36, 700), tx0 + tile_w / 2, ty0 + S(6), color)
        draw_centered(d, label, F(16, 500), tx0 + tile_w / 2, ty0 + S(52), INK_SECONDARY)

    # 7-day bar chart card.
    chart_box = (cx0 + cip, cy0 + S(306), cx1 - cip, cy0 + S(456))
    glass_card(chart_box, S(18), shadow=False)
    d.text((chart_box[0] + S(16), chart_box[1] + S(12)), "近 7 天专注分钟", font=F(18, 600), fill=INK_SECONDARY)
    chart_inner_x0 = chart_box[0] + S(18)
    chart_inner_x1 = chart_box[2] - S(18)
    baseline = chart_box[3] - S(26)
    bar_max_h = S(58)
    values = [25, 50, 0, 40, 75, 30, 60]
    weekdays = ["一", "二", "三", "四", "五", "六", "日"]
    slot = (chart_inner_x1 - chart_inner_x0) / 7
    bar_w = max(4, int(slot * 0.52))
    for i, v in enumerate(values):
        bx = chart_inner_x0 + int(slot * i + slot / 2)
        bh = int(bar_max_h * v / 80) if v > 0 else S(4)
        by = baseline - bh
        is_today = i == 6
        color = ACCENT if is_today else ACCENT + (90,)
        d.rounded_rectangle((bx - bar_w // 2, by, bx + bar_w // 2, baseline),
                            radius=max(2, S(4)), fill=color)
        if v > 0:
            draw_centered(d, str(v), F(12, 600), bx, by - S(15), ACCENT_DEEP if is_today else INK_MUTED)
        draw_centered(d, weekdays[i], F(13, 500), bx, baseline + S(5), INK_MUTED)

    # Month calendar card (fixed 6-row grid kept inside the card).
    cal_box = (cx0 + cip, cy0 + S(468), cx1 - cip, cy1 - S(96))
    glass_card(cal_box, S(18), shadow=False)
    d.text((cal_box[0] + S(16), cal_box[1] + S(10)), "月历打卡", font=F(17, 600), fill=INK_SECONDARY)
    grid_top = cal_box[1] + S(34)
    grid_x0 = cal_box[0] + S(14)
    grid_w = cal_box[2] - cal_box[0] - 2 * S(14)
    cell_w = grid_w / 7
    cell_h = S(22)
    tier_fills = [TRACK + (120,), ACCENT + (30,), ACCENT + (66,), ACCENT + (112,), ACCENT + (168,)]
    for r in range(6):
        for c in range(7):
            day = r * 7 + c - 2  # Monday-first offset for a plausible month
            if day < 1 or day > 31:
                continue
            tier = min(4, (day * 7 + c * 3) % 5)
            cx_cell = grid_x0 + c * cell_w + cell_w / 2
            cy_cell = grid_top + r * (cell_h + S(3)) + cell_h / 2
            box = (cx_cell - cell_w / 2 + S(2), cy_cell - cell_h / 2,
                   cx_cell + cell_w / 2 - S(2), cy_cell + cell_h / 2)
            d.rounded_rectangle(box, radius=S(5), fill=tier_fills[tier])
            draw_centered(d, str(day), F(11, 600), cx_cell, cy_cell - S(6), INK)

    # Recent records (two rows below the calendar card).
    records = [("25 分钟 · 专注", "自然完成", SUCCESS_INK, SUCCESS_SOFT),
               ("10 分钟 · 短休", "已完成", INK_SECONDARY, TRACK + (255,))]
    for i, (text, tag, tag_ink, tag_bg) in enumerate(records):
        ry = cy1 - S(88) + i * S(44)
        d.ellipse((cx0 + cip, ry + S(8), cx0 + cip + S(12), ry + S(20)), fill=SUCCESS_INK + (255,))
        d.text((cx0 + cip + S(22), ry + S(2)), text, font=F(16, 500), fill=INK)
        tag_w = int(text_width(d, tag, F(15, 600))) + S(24)
        tag_box = (cx1 - cip - tag_w, ry, cx1 - cip, ry + S(28))
        rounded_pill(d, tag_box, fill=tag_bg, radius=S(14))
        draw_centered(d, tag, F(15, 600), (tag_box[0] + tag_box[2]) / 2, ry + S(4), tag_ink)

    return img


# --------------------------------------------------------------------------- #
# Poster / detail / square compositions
# --------------------------------------------------------------------------- #

def make_wide_poster(screenshot: Image.Image | None, font_path: Path | None,
                     title_zh: str, title_en: str, subtitle: str) -> Image.Image:
    canvas = gradient_bg((W, H)).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)

    font_badge = load_font(34, 600, font_path)
    font_title = load_font(168, 700, font_path)
    font_title_en = load_font(104, 700, font_path)
    font_sub = load_font(42, 400, font_path)
    font_chip = load_font(32, 600, font_path)
    font_footer = load_font(30, 400, font_path)

    left_x = 150
    # Badge pill.
    badge_text = "PICO SPATIAL COMPOSE · FOCUSSPACE"
    bw = text_width(d, badge_text, font_badge) + 64
    rounded_pill(d, (left_x, 132, left_x + int(bw), 206), fill=ACCENT, radius=37)
    d.text((left_x + 32, 146), badge_text, font=font_badge, fill=WHITE)

    # Titles.
    d.text((left_x - 6, 250), title_zh, font=font_title, fill=INK)
    d.text((left_x, 470), title_en, font=font_title_en, fill=ACCENT)

    # Subtitle (kept short so it stays above the feature chips).
    draw_text_block(d, subtitle, (left_x, 648), font_sub, INK_SECONDARY,
                    max_width=1020, line_gap=14)

    # Feature chips.
    chips = ["番茄钟 25/5 · 50/10", "五轨白噪音混音", "原创电子木鱼", "中英双语 · 离线零权限"]
    cx = left_x
    cy = 900
    for chip in chips:
        cw = int(text_width(d, chip, font_chip)) + 56
        ch = 72
        if cx + cw > 1180:
            cx = left_x
            cy += 92
        rounded_pill(d, (cx, cy, cx + cw, cy + ch), fill=(255, 255, 255, 235),
                     outline=(210, 222, 246, 255), width=2, radius=36)
        d.text((cx + 28, cy + 16), chip, font=font_chip, fill=INK)
        cx += cw + 24

    d.text((left_x, 1300),
           "github.com/Boulea7/focusspace-xr  ·  离线运行 · 无账号 · 不申请网络权限",
           font=font_footer, fill=INK_MUTED)

    # Right-side glass frame with screenshot/mock. The frame is aspect-matched
    # to a real capture so the full interface (title bar + bottom actions) is
    # scaled in at its native ratio without cropping any edge.
    frame_area = (1230, 300, 2420, 1080)
    frame_box = (
        aspect_fit_box(frame_area, screenshot.size)
        if screenshot is not None
        else frame_area
    )
    decorative_rings(canvas, (1180, 240, 2470, 1140))
    shot = screenshot if screenshot is not None else render_focusspace_mock(
        frame_area[2] - frame_area[0], frame_area[3] - frame_area[1], font_path
    )
    rounded_frame(canvas, shot, frame_box, radius=44)

    # Small floating caption under the frame (width fitted to text). The frame
    # embeds the W1 dual-column overview only (no W2 stats window), so the
    # caption must describe W1's timer + woodfish same-frame composition.
    cap_font = load_font(34, 600, font_path)
    cap_text = "W1 专注舱 · 计时与木鱼同屏"
    cap_w = int(text_width(d, cap_text, cap_font)) + 64
    cap_box = (1230, 1110, 1230 + cap_w, 1180)
    rounded_pill(d, cap_box, fill=INK + (235,), radius=35)
    d.text((cap_box[0] + 32, 1126), cap_text, font=cap_font, fill=WHITE)

    return canvas.convert("RGB")


def make_detail(screenshot: Image.Image | None, font_path: Path | None,
                caption_zh: str, caption_en: str,
                frame_area: tuple[int, int, int, int] | None = None) -> Image.Image:
    canvas = gradient_bg((W, H), (255, 255, 255), DETAIL_BG_BOTTOM).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)
    font_cap = load_font(92, 700, font_path)
    font_cap_en = load_font(46, 700, font_path)
    d.text((110, 70), caption_zh, font=font_cap, fill=INK)
    d.text((114, 196), caption_en, font=font_cap_en, fill=ACCENT)

    # Aspect-match the frame to the capture: the 16:9 headset screen goes into
    # the wide detail area at full ratio instead of being cover-cropped, which
    # would cut the app title bar and the bottom action buttons. Portrait stats
    # captures pass the taller PORTRAIT_DETAIL_FRAME_AREA so their KPIs stay legible.
    area = frame_area or DETAIL_FRAME_AREA
    frame_box = (
        aspect_fit_box(area, screenshot.size)
        if screenshot is not None
        else area
    )
    shot = screenshot if screenshot is not None else render_focusspace_mock(
        area[2] - area[0], area[3] - area[1], font_path
    )
    rounded_frame(canvas, shot, frame_box, radius=40)
    return canvas.convert("RGB")


def run_detail_set(root: Path, out_dir: Path, font_path: Path | None) -> int:
    """Render the ordered DETAIL_SET_MANIFEST into detail-1.jpg .. detail-7.jpg.

    Every output is re-opened and checked for the exact 2560x1440 size and the
    5 MiB JPEG ceiling; returns 1 if any item is missing or fails verification.
    """
    screens_dir = root / "store" / "screens"
    out_dir.mkdir(parents=True, exist_ok=True)
    all_ok = True
    for src_name, caption_zh, caption_en, out_name in DETAIL_SET_MANIFEST:
        src_path = screens_dir / src_name
        used_name = src_name
        if not src_path.exists():
            fallback = DETAIL_SOURCE_FALLBACK.get(src_name)
            if fallback and (screens_dir / fallback).exists():
                src_path = screens_dir / fallback
                used_name = fallback
                print(f"[..] {src_name} missing; falling back to {fallback}")
            else:
                print(f"[FAIL] {out_name}: source screenshot not found: {src_path}", file=sys.stderr)
                all_ok = False
                continue
        try:
            shot = Image.open(src_path)
            portrait = shot.size[1] > shot.size[0]
            frame_area = PORTRAIT_DETAIL_FRAME_AREA if portrait else DETAIL_FRAME_AREA
            detail = make_detail(shot, font_path, caption_zh, caption_en, frame_area=frame_area)
            out_path = out_dir / out_name
            nbytes = save_jpg_limited(detail, out_path, MAX_JPG_BYTES)
            with Image.open(out_path) as check:
                size_ok = check.size == (W, H)
            bytes_ok = out_path.stat().st_size <= MAX_JPG_BYTES
            ok = size_ok and bytes_ok
            all_ok = all_ok and ok
            print(
                f"[{'ok' if ok else 'FAIL'}] store/{out_name} <- screens/{used_name} "
                f"({shot.size[0]}x{shot.size[1]}{', portrait area' if portrait else ''}) "
                f"{W}x{H} JPEG {nbytes // 1024} KiB; caption={caption_zh}"
            )
        except Exception as exc:  # noqa: BLE001 - report and continue the matrix
            all_ok = False
            print(f"[FAIL] store/{out_name}: {type(exc).__name__}: {exc}", file=sys.stderr)
    if not all_ok:
        print("ERROR: detail-set verification failed.", file=sys.stderr)
        return 1
    print("Detail set complete: 7 real-frame detail images at 2560x1440 (<= 5 MiB each).")
    return 0


def make_square_poster(icon: Image.Image | None, font_path: Path | None,
                       title_zh: str, title_en: str) -> Image.Image:
    canvas = gradient_bg((SQUARE, SQUARE), (255, 255, 255), SQUARE_BG_BOTTOM).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)
    if icon is not None:
        icon = cover_fit(icon.convert("RGBA"), 460, 460)
        mask = Image.new("L", (460, 460), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, 460, 460), radius=104, fill=255)
        # Soft shadow under icon.
        sh = Image.new("RGBA", (SQUARE, SQUARE), (0, 0, 0, 0))
        sd = ImageDraw.Draw(sh)
        sd.rounded_rectangle((282, 250, 742, 710), radius=104, fill=(31, 36, 48, 80))
        sh = sh.filter(ImageFilter.GaussianBlur(30))
        canvas.alpha_composite(sh)
        canvas.paste(icon, (282, 220), mask)
    font_title = load_font(118, 700, font_path)
    font_en = load_font(64, 700, font_path)
    zh_w = text_width(d, title_zh, font_title)
    d.text(((SQUARE - zh_w) / 2, 760), title_zh, font=font_title, fill=INK)
    en_w = text_width(d, title_en, font_en)
    d.text(((SQUARE - en_w) / 2, 900), title_en, font=font_en, fill=ACCENT)
    return canvas.convert("RGB")


def save_jpg_limited(image: Image.Image, path: Path, max_bytes: int) -> int:
    quality = JPEG_START_QUALITY
    while quality >= 55:
        buf = io.BytesIO()
        image.save(buf, format="JPEG", quality=quality, optimize=True)
        data = buf.getvalue()
        if len(data) <= max_bytes or quality == 55:
            path.write_bytes(data)
            return len(data)
        quality -= 5
    raise RuntimeError("could not compress JPEG under limit")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate FocusSpace poster/detail/square JPGs.")
    default_root = Path(__file__).resolve().parent.parent
    parser.add_argument("--root", type=Path, default=default_root)
    parser.add_argument("--out-dir", type=Path, default=None, help="Output directory (default: <root>/store)")
    parser.add_argument("--screenshot", type=Path, default=None, help="Real screenshot PNG/JPG (any size)")
    parser.add_argument("--font", type=Path, default=None, help="TTF/OTF font (default: bundled Noto Sans SC)")
    parser.add_argument("--title", default="专注舱", help="Chinese title")
    parser.add_argument("--title-en", default="FocusSpace", help="English title")
    parser.add_argument(
        "--subtitle",
        default="番茄钟 25/5、50/10 与 1–120 分钟自定义；五轨可混音白噪音（CC0 与程序合成）；"
        "原创暖木电子木鱼；休息呼吸引导与独立统计窗口；完全离线、无账号、不申请网络权限。",
    )
    parser.add_argument("--caption", default="电子木鱼 · 注视捏合即敲击")
    parser.add_argument("--caption-en", default="Original warm-wood fish, pomodoro, soundscapes and stats")
    parser.add_argument(
        "--detail-set",
        action="store_true",
        help="Render the seven-image DETAIL_SET_MANIFEST (store/detail-1.jpg .. detail-7.jpg) from store/screens real frames and exit.",
    )
    args = parser.parse_args(argv)

    root = args.root.resolve()
    out_dir = (args.out_dir or (root / "store")).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)
    font_path = args.font.resolve() if args.font else None

    if args.detail_set:
        return run_detail_set(root, out_dir, font_path)

    screenshot = None
    if args.screenshot is not None:
        shot_path = args.screenshot.resolve()
        if not shot_path.exists():
            print(f"ERROR: screenshot not found: {shot_path}", file=sys.stderr)
            return 2
        screenshot = Image.open(shot_path)
        print(f"[..] using screenshot {shot_path} ({screenshot.size})")
    else:
        print("[..] no --screenshot given; rendering FocusSpace-branded script mock")

    poster = make_wide_poster(screenshot, font_path, args.title, args.title_en, args.subtitle)
    detail = make_detail(screenshot, font_path, args.caption, args.caption_en)

    icon = None
    for candidate in (root / "store/icon-1024.jpg",
                     root / "app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png"):
        if candidate.exists():
            icon = Image.open(candidate)
            break
    square = make_square_poster(icon, font_path, args.title, args.title_en)

    outputs = [
        (poster, out_dir / "poster-2560x1440.jpg", (W, H)),
        (detail, out_dir / "detail-1.jpg", (W, H)),
        (square, out_dir / "square-poster-1024.jpg", (SQUARE, SQUARE)),
    ]
    ok = True
    for image, path, expected_size in outputs:
        nbytes = save_jpg_limited(image, path, MAX_JPG_BYTES)
        with Image.open(path) as check:
            size_ok = check.size == expected_size
        size_ok = size_ok and nbytes <= MAX_JPG_BYTES
        ok = ok and size_ok
        try:
            shown_path: Path | str = path.relative_to(root)
        except ValueError:
            # --out-dir may point outside the repository (e.g. a temp dir).
            shown_path = path
        print(f"[{'ok' if size_ok else 'FAIL'}] {shown_path} "
              f"{expected_size[0]}x{expected_size[1]} JPEG {nbytes // 1024} KiB (limit 5 MiB)")
    if not ok:
        print("ERROR: poster pipeline verification failed.", file=sys.stderr)
        return 1
    print("Poster pipeline complete: poster/detail frame the real screenshot at "
          "its full aspect ratio (no interface-edge crop); square uses the brand icon.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
