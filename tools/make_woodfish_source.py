#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
make_woodfish_source.py — original FocusSpace wooden-fish icon source.

Draws the project's original warm-wood muyu (electronic wooden fish) mark as a
1024x1024 transparent PNG, using the same warm-wood token colors and shape
language as the in-app Compose Canvas (`WoodfishPad.drawWoodfishBody`):
vertical wood gradient (#D9A066 -> #C98A4B -> #8F5E33), grain arcs, an
upper-left softbox highlight, the carved mouth slit with a warm inner edge
and two end notches, plus a soft contact shadow and a faint gold halo.

The output is the single source consumed by `tools/make_icon.py`
(`store/source/icon-source-1024.png` -> store/icon-1024.jpg, the R1001 three
layers and the flat launcher icon). No third-party brand artwork is used; the
mark is generated deterministically with Pillow (SS=4 supersampling).

Requirements: Pillow (same as make_icon.py). Example:

    .venv/bin/python -I tools/make_woodfish_source.py
    .venv/bin/python -I tools/make_icon.py --accent '#2E5BFF'
"""

from __future__ import annotations

import argparse
import math
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter, ImageOps
except ImportError:  # pragma: no cover - helpful message for creators
    raise SystemExit(
        "ERROR: Pillow is required by tools/make_woodfish_source.py.\n"
        "Install into a venv: python3 -m venv .venv && .venv/bin/pip install pillow"
    )

SIZE = 1024
SS = 4  # supersampling factor

# FocusTokens warm-wood / gold palette (RGB).
WOOD_LIGHT = (217, 160, 102)   # #D9A066
WOOD_MAIN = (201, 138, 75)     # #C98A4B
WOOD_DARK = (143, 94, 51)      # #8F5E33
WOOD_DEEP = (110, 69, 37)      # #6E4525
WOOD_SLIT = (94, 58, 30)       # #5E3A1E
GOLD = (232, 169, 78)          # #E8A94E
SHADOW = (110, 69, 37)


def lerp(a: int, b: int, t: float) -> int:
    return int(round(a + (b - a) * t))


def wood_gradient(width: int, height: int) -> Image.Image:
    """Vertical wood gradient with the FocusTokens WoodBrush stops."""
    stops = ((0.00, WOOD_LIGHT), (0.46, WOOD_MAIN), (1.00, WOOD_DARK))
    column = Image.new("RGBA", (1, height))
    px = column.load()
    for y in range(height):
        t = y / max(1, height - 1)
        for i in range(len(stops) - 1):
            t0, c0 = stops[i]
            t1, c1 = stops[i + 1]
            if t <= t1 or i == len(stops) - 2:
                lt = (t - t0) / max(1e-6, t1 - t0)
                px[0, y] = (
                    lerp(c0[0], c1[0], lt),
                    lerp(c0[1], c1[1], lt),
                    lerp(c0[2], c1[2], lt),
                    255,
                )
                break
    return column.resize((width, height), Image.Resampling.BILINEAR)


def radial_glow(size: int, color: tuple[int, int, int], max_alpha: int) -> Image.Image:
    grad = Image.radial_gradient("L").resize((size, size), Image.Resampling.BILINEAR)
    grad = ImageOps.invert(grad)
    alpha = grad.point(lambda v: int(v * max_alpha / 255))
    glow = Image.new("RGBA", (size, size), color + (0,))
    glow.putalpha(alpha)
    return glow


def draw_woodfish(k: int) -> Image.Image:
    """Render the mark at SIZE*k; coordinates below are final 1024 px units."""
    s = SIZE * k
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))

    # The Compose drawWoodfishBody coordinate space is a W=H box whose geometry
    # is scaled to fit the make_icon.py framing: the generated glass plate is a
    # 560x380 rounded rect (232..792 x, 322..702 y) inside the 688 px ring, and
    # the pipeline docs ask for the mark inside a ~460 px safe area. A 560 px
    # drawing box centered near (512, 520) yields a ~480x390 body that sits
    # inside the plate/ring without covering the framing.
    w = 560.0
    cx = 512.0
    cy = 520.0
    body_w = w * 0.86
    body_h = w * 0.70
    left = cx - body_w / 2
    top = cy - body_h / 2

    def X(v: float) -> int:
        return int(round(v * k))

    # ---- Faint warm-gold halo behind the mark ----
    halo = radial_glow(s, GOLD, 56)
    img = Image.alpha_composite(img, halo)

    # ---- Soft warm contact shadow ----
    shadow_layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow_layer)
    sh_box = (
        X(cx - body_w * 0.46),
        X(top + body_h * 0.86),
        X(cx + body_w * 0.46),
        X(top + body_h * 0.86 + body_h * 0.20),
    )
    sd.ellipse(sh_box, fill=SHADOW + (96,))
    shadow_layer = shadow_layer.filter(ImageFilter.GaussianBlur(22 * k))
    img = Image.alpha_composite(img, shadow_layer)

    # ---- Main wooden body: vertical gradient clipped to an oval ----
    bw, bh = X(body_w), X(body_h)
    body_mask = Image.new("L", (bw, bh), 0)
    ImageDraw.Draw(body_mask).ellipse((0, 0, bw, bh), fill=255)
    grad = wood_gradient(bw, bh)
    body_layer = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
    body_layer.paste(grad, (0, 0), body_mask)
    img.alpha_composite(body_layer, (X(left), X(top)))

    # ---- Strokes (grain / highlight / slit) on separate alpha layers ----
    strokes = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(strokes)

    # Wood grain arcs (dark warm lines, low alpha).
    grain_color = WOOD_DEEP + (72,)
    for i in range(1, 5):
        inset = body_w * (0.10 + i * 0.075)
        arc_box = (
            X(left + inset * 0.5),
            X(top + body_h * (0.10 + i * 0.05)),
            X(left + inset * 0.5 + body_w - inset),
            X(top + body_h * (0.10 + i * 0.05) + body_h * (0.80 - i * 0.08)),
        )
        d.arc(arc_box, start=205, end=335, fill=grain_color, width=max(2, X(w * 0.008)))

    # Upper-left softbox highlight arc.
    hl_box = (
        X(left + body_w * 0.10),
        X(top + body_h * 0.08),
        X(left + body_w * 0.10 + body_w * 0.80),
        X(top + body_h * 0.08 + body_h * 0.62),
    )
    d.arc(hl_box, start=205, end=315, fill=(255, 255, 255, 128), width=max(3, X(w * 0.022)))

    # Carved mouth slit (signature muyu opening) with round caps.
    slit_y = cy + body_h * 0.16
    slit_start = (cx - body_w * 0.30, slit_y)
    slit_end = (cx + body_w * 0.30, slit_y - body_h * 0.02)
    slit_w = max(6, X(w * 0.055))
    d.line(
        (X(slit_start[0]), X(slit_start[1]), X(slit_end[0]), X(slit_end[1])),
        fill=WOOD_SLIT + (255,),
        width=slit_w,
    )
    for px, py in (slit_start, slit_end):
        r = slit_w / 2
        d.ellipse((X(px) - r, X(py) - r, X(px) + r, X(py) + r), fill=WOOD_SLIT + (255,))

    # Warm inner edge highlight just above the slit.
    edge_w = max(2, X(w * 0.014))
    off = w * 0.028
    d.line(
        (
            X(slit_start[0]),
            X(slit_start[1] - off),
            X(slit_end[0]),
            X(slit_end[1] - off),
        ),
        fill=WOOD_LIGHT + (140,),
        width=edge_w,
    )

    # Two carved end notches.
    notch_r = max(4, X(w * 0.020))
    for px, py in (slit_start, slit_end):
        d.ellipse(
            (X(px) - notch_r, X(py) - notch_r, X(px) + notch_r, X(py) + notch_r),
            fill=WOOD_DEEP + (128,),
        )

    img = Image.alpha_composite(img, strokes)

    # Downsample to the final 1024 source.
    return img.resize((SIZE, SIZE), Image.Resampling.LANCZOS)


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate the original FocusSpace woodfish icon source PNG.")
    default_out = Path(__file__).resolve().parent.parent / "store/source/icon-source-1024.png"
    parser.add_argument("--out", type=Path, default=default_out, help="Output PNG path (default: store/source/icon-source-1024.png)")
    args = parser.parse_args()

    out = args.out.resolve()
    out.parent.mkdir(parents=True, exist_ok=True)
    mark = draw_woodfish(SS)
    mark.save(out, format="PNG", optimize=True)
    with Image.open(out) as check:
        assert check.size == (SIZE, SIZE), check.size
    print(f"[ok] wrote original woodfish source {out} ({out.stat().st_size // 1024} KiB, {SIZE}x{SIZE} RGBA)")
    print("[next] run: python3 -I tools/make_icon.py --accent '#2E5BFF'")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
