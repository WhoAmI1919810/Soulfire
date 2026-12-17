"""Render docs/showcase/07_claude_art_polish.png: original | Codex pass | Claude polish.

Usage (from the repo root):
    PYTHONPATH=<pylib> python3 scripts/render_art_polish_compare.py \
        [--before /tmp/soulfire_art_before] [--codex /tmp/soulfire_codex_art] [--codex-java /tmp/claude_codex_java]

Each snapshot directory mirrors assets/soulfire (models/ + textures/). Entity cage geometry is read from
the matching *Renderer.java (current tree for Claude, --codex-java for the Codex pass) and, for the original
version, from its known box layout.
"""
import argparse
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import render_asset_reference as r  # noqa: E402

r.load_png_rgba = lambda p: np.array(Image.open(p).convert("RGBA"))
CURRENT = ROOT / "src/main/resources/assets/soulfire"
JAVA = ROOT / "src/main/java/com/soulfire/client"
DIRS = ("north", "south", "east", "west", "up", "down")
FONT_CJK = "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc"
FONT_LAT = "/usr/share/fonts/truetype/lato/Lato-{}.ttf"


def use(root: Path):
    r.ASSETS = root
    r.TEX.cache.clear()


def tex(root: Path, name: str):
    p = root / "textures" / f"{name}.png"
    return np.array(Image.open(p).convert("RGBA")) if p.exists() else None


# ---------------------------------------------------------------- entity cages
def mesh_box(iso, t, args, shade=True):
    """LanternMesh.box(x, y, z, w, h, d, sideU, sideV, capU, capV) -> IsoRenderer box."""
    x, y, z, w, h, d, su, sv, cu, cv = args
    specs = {}
    for k in DIRS:
        if k in ("up", "down"):
            specs[k] = (t, (cu, cv, cu + w, cv + d))
        else:
            span = d if k in ("east", "west") else w
            specs[k] = (t, (su, sv, su + span, sv + h))
    iso.draw_box([x, y, z], [x + w, y + h, z + d], specs, shade=shade, double_sided=True)


def java_cage(src: str):
    """Return (cage boxes, core boxes, core lift, flame quads) parsed from a lantern renderer."""
    loops = {v: tuple(map(int, m)) for v, *m in
             re.findall(r"for \(int (\w) = (-?\d+); \w <= (-?\d+); \w \+= (\d+)\)", src)}
    boxes = {"cage": [], "core": []}
    for group, args in re.findall(r"(cage|core)\.box\(([^)]+)\)", src):
        vals = [a.strip() for a in args.split(",")]
        if "x" in vals or "z" in vals:
            xs = range(loops["x"][0], loops["x"][1] + 1, loops["x"][2])
            zs = range(loops["z"][0], loops["z"][1] + 1, loops["z"][2])
            for xv in xs:
                for zv in zs:
                    boxes[group].append([xv if v == "x" else zv if v == "z" else int(v) for v in vals])
        else:
            boxes[group].append([int(v) for v in vals])
    lift = float(re.search(r"poseStack\.translate\(0, ([\d.]+), 0\);", src).group(1))
    flames = [tuple(map(int, f)) for f in re.findall(r"core\.flame\((-?\d+), (-?\d+), (-?\d+), (-?\d+)\)", src)]
    glow = re.search(r'"textures/entity/(\w+_glow)\.png"', src)
    return boxes["cage"], boxes["core"], lift, flames, glow.group(1) if glow else None


def render_cage(root: Path, big: bool, java_dir: Path | None):
    name = "sovereign_lantern" if big else "dark_soul_core"
    t = tex(root, "entity/" + name)
    iso = r.IsoRenderer(330, 330, 29, 19, 6.4 if big else 14, (0, 15 if big else 6.5, 0))
    if java_dir is None:  # original release layout (solid lantern blocks)
        if big:
            mesh_box(iso, t, (-10, 0, -10, 20, 20, 20, 0, 0, 0, 20), shade=False)
            mesh_box(iso, t, (-7, 20, -7, 14, 5, 14, 20, 0, 20, 5), shade=False)
        else:
            mesh_box(iso, t, (-5, 0, -5, 10, 9, 10, 0, 0, 0, 9), shade=False)
            mesh_box(iso, t, (-3, 9, -3, 6, 3, 6, 10, 0, 10, 3), shade=False)
        return iso.to_rgba()
    src = (java_dir / (("SovereignLantern" if big else "DarkSoulCore") + "Renderer.java")).read_text()
    mesh = (java_dir / "LanternMesh.java").read_text()
    fu = int(re.search(r"uv\((\d+)\), uv\(14\)", mesh).group(1))
    cage, core, lift, flames, glow = java_cage(src)
    g = tex(root, "entity/" + glow) if glow else None
    for b in cage:
        mesh_box(iso, t, b)
    if g is not None:
        for b in cage:
            mesh_box(iso, g, b, shade=False)
    for b in core:
        b = list(b)
        b[1] += lift
        mesh_box(iso, t, b, shade=False)
    for x0, z0, x1, z1 in flames:
        quad = np.array([[x0, lift - 7, z0], [x1, lift - 7, z1], [x1, lift + 7, z1], [x0, lift + 7, z0]], float)
        iso.draw_quad(quad, np.array([[fu, 14], [fu + 8, 14], [fu + 8, 0], [fu, 0]], float), t,
                      shade=False, double_sided=True)
    return iso.to_rgba()


# ---------------------------------------------------------------- blocks / mobs
def block(root: Path, models, yaw=30.0):
    use(root)
    models = [m for m in models if (root / "models/block" / f"{m}.json").exists()]
    return r.render_mc_block_models(models, size=330, scale=10, center=(8, 8, 8), yaw_deg=yaw)


def skeleton(root: Path):
    use(root)
    return r.render_cindered_skeleton_3d(size=340)


def skin(root: Path):
    t = Image.open(root / "textures/entity/cindered_skeleton.png").convert("RGBA")
    return np.array(t.resize((t.width * 5, t.height * 5), Image.Resampling.NEAREST))


def pair(a, b, gap=18):
    a, b = (Image.fromarray(v) if isinstance(v, np.ndarray) else v for v in (a, b))
    a, b = a.crop(a.getbbox()), b.crop(b.getbbox())
    out = Image.new("RGBA", (a.width + b.width + gap, max(a.height, b.height)))
    out.paste(a, (0, out.height - a.height), a)
    out.paste(b, (a.width + gap, out.height - b.height), b)
    return np.array(out)


ROWS = [
    ("烬骸 · 3D", "Cindered skeleton", lambda root, jd: skeleton(root)),
    ("烬骸 · 贴图", "Skin 64×32", lambda root, jd: skin(root)),
    ("烬骸头颅", "Cindered skull", lambda root, jd: block(root, ["cindered_skull"], 150)),
    ("灵魂火盆", "Soul brazier", lambda root, jd: block(root, ["soul_brazier_base", "soul_brazier_crystal"])),
    ("灵魂感测灯", "Sensor lantern  off | lit",
     lambda root, jd: pair(block(root, ["soul_sensor_lantern"]), block(root, ["soul_sensor_lantern_lit"]))),
    ("暗魂核心", "Dark soul core", lambda root, jd: render_cage(root, False, jd)),
    ("君主灯笼", "Sovereign lantern", lambda root, jd: render_cage(root, True, jd)),
]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--before", default="/tmp/soulfire_art_before")
    ap.add_argument("--codex", default="/tmp/soulfire_codex_art")
    ap.add_argument("--codex-java", default="/tmp/claude_codex_java")
    ap.add_argument("--out", default=str(ROOT / "docs/showcase/07_claude_art_polish.png"))
    a = ap.parse_args()
    columns = [("BEFORE", "原版首发", Path(a.before), None, "#8896A5"),
               ("CODEX", "Codex 改版", Path(a.codex), Path(a.codex_java), "#C9A46A"),
               ("CLAUDE", "Claude 重绘", CURRENT, JAVA, "#7ADDE0")]
    label_w, col_w, row_h, top = 300, 560, 300, 210
    W, H = label_w + col_w * 3 + 40, top + row_h * len(ROWS) + 40
    canvas = Image.new("RGB", (W, H), "#10151C")
    dr = ImageDraw.Draw(canvas)
    cjk = lambda s: ImageFont.truetype(FONT_CJK, s)
    lat = lambda s, b=True: ImageFont.truetype(FONT_LAT.format("Bold" if b else "Regular"), s)
    dr.text((56, 40), "SOULFIRE", font=lat(64), fill="#DAF7F8")
    dr.text((380, 62), "Claude art polish", font=lat(36, False), fill="#92B4BE")
    dr.text((56, 122), "以原版 skeleton / crying_obsidian / blackstone / soul_lantern 像素为底重绘 · 全部整数像素块",
            font=cjk(26), fill="#77BFC4")
    for c, (tag, zh, *_rest, col) in enumerate(columns):
        x = label_w + col_w * c
        dr.rectangle((x + 8, top - 44, x + col_w - 8, top - 6), fill="#18212B")
        dr.text((x + 24, top - 40), tag, font=lat(26), fill=col)
        dr.text((x + 150, top - 40), zh, font=cjk(26), fill=col)
    bad = []
    for j, (zh, en, fn) in enumerate(ROWS):
        y = top + row_h * j
        if j:
            dr.line((40, y, W - 40, y), fill="#24303C", width=2)
        dr.text((56, y + row_h / 2 - 34), zh, font=cjk(32), fill="#D5E8EC")
        dr.text((56, y + row_h / 2 + 10), en, font=lat(22, False), fill="#8FA6AE")
        cells = []
        for _tag, _zh, root, jd, _col in columns:
            im = Image.fromarray(fn(root, jd))
            box = im.getbbox()
            if box is None:
                bad.append((zh, _tag))
                im = Image.new("RGBA", (1, 1))
            cells.append(im.crop(box) if box else im)
        # common scale per row so real size differences stay visible
        sc = min((col_w - 60) / max(c.width for c in cells), (row_h - 36) / max(c.height for c in cells))
        for c, im in enumerate(cells):
            im = im.resize((max(1, round(im.width * sc)), max(1, round(im.height * sc))), Image.Resampling.NEAREST)
            cx, cy = label_w + col_w * c + col_w // 2, y + row_h // 2
            canvas.paste(im, (cx - im.width // 2, cy - im.height // 2), im)
    canvas.save(a.out)
    Image.open(a.out).verify()
    print(a.out, canvas.size, "empty cells:", bad or "none")


if __name__ == "__main__":
    main()
