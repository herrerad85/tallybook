"""
uv run --with skia-python==144.1 --with numpy==2.5.5 python scripts/dot-icons/generate.py
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

import numpy as np
import skia

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, "..", ".."))
DRAWABLES = os.path.join(ROOT, "app", "src", "main", "res", "drawable")
OVERRIDES = os.path.join(HERE, "overrides")
ASSET = os.path.join(ROOT, "app", "src", "main", "assets", "resources", "dot_icons.txt")
PREFIX = "ic_icon_"
A = "{http://schemas.android.com/apk/res/android}"
BOX0, BOX1 = 35.457, 101.457
N, K, BASE, GROW = 17, 1440, 360, 3


def drawable_svg(path):
    root = ET.parse(path).getroot()
    out = []

    def walk(el, skip_first):
        first = skip_first
        for c in el:
            if c.tag == "path":
                if first:
                    first = False
                    continue
                d = c.get(A + "pathData")
                if c.get(A + "strokeColor"):
                    out.append(f'<path d="{d}" fill="none" stroke="#000" stroke-width="{c.get(A + "strokeWidth")}" '
                               f'stroke-linecap="{c.get(A + "strokeLineCap", "butt")}" stroke-linejoin="{c.get(A + "strokeLineJoin", "miter")}"/>')
                else:
                    out.append(f'<path d="{d}" fill="#000"/>')
            elif c.tag == "group":
                t = (f'translate({c.get(A + "translateX", "0")},{c.get(A + "translateY", "0")}) '
                     f'scale({c.get(A + "scaleX", "1")},{c.get(A + "scaleY", "1")})')
                out.append(f'<g transform="{t}">')
                walk(c, False)
                out.append("</g>")

    walk(root, True)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{BOX0} {BOX0} {BOX1 - BOX0} {BOX1 - BOX0}">'
            + "".join(out) + "</svg>")


def override_svg(path):
    s = open(path, encoding="utf-8").read()
    s = re.sub(r"<!--.*?-->", "", s, flags=re.S).strip()
    head, rest = s.split(">", 1)
    head = re.sub(r'\s(?:width|height)="[^"]*"', "", head)
    return (head + ">" + rest).replace("currentColor", "#000")


def coverage(svg):
    data = svg.encode()
    dom = skia.SVGDOM.MakeFromStream(skia.MemoryStream(data))
    if dom is None:
        raise RuntimeError("SVG did not parse")
    dom.setContainerSize(skia.Size(K, K))
    surface = skia.Surface(K, K)
    canvas = surface.getCanvas()
    canvas.clear(skia.ColorTRANSPARENT)
    dom.render(canvas)
    alpha = surface.makeImageSnapshot().toarray()[:, :, 3].astype(np.float32) / 255.0
    step = K // BASE
    base = alpha.reshape(BASE, step, BASE, step).mean(axis=(1, 3)) > 0.5
    padded = np.pad(base, GROW)
    grown = padded.copy()
    for dy in range(-GROW, GROW + 1):
        for dx in range(-GROW, GROW + 1):
            if dx * dx + dy * dy <= GROW * GROW:
                grown |= np.roll(np.roll(padded, dy, 0), dx, 1)
    m = grown[GROW:-GROW, GROW:-GROW].astype(np.float32)
    e = np.linspace(0, BASE, N + 1).astype(int)
    return np.array([[m[e[i]:e[i + 1], e[j]:e[j + 1]].mean() for j in range(N)] for i in range(N)])


def rows(grid):
    return ["".join(f"{int(round(min(1.0, max(0.0, v)) * 255)):02x}" for v in row) for row in grid]


def main():
    names = sorted(f[len(PREFIX):-len(".xml")] for f in os.listdir(DRAWABLES)
                   if f.startswith(PREFIX) and f.endswith(".xml"))
    lines = []
    for name in names:
        override = os.path.join(OVERRIDES, name + ".svg")
        if os.path.exists(override):
            svg = override_svg(override)
        else:
            svg = drawable_svg(os.path.join(DRAWABLES, PREFIX + name + ".xml"))
        lines.append(name)
        lines.extend(rows(coverage(svg)))
    with open(ASSET, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")
    print(len(names), "grids written to", os.path.relpath(ASSET, ROOT))


if __name__ == "__main__":
    sys.exit(main())
