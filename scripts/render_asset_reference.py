#!/usr/bin/env python3
"""
Render 4 high-resolution visual reference sheets for all Soulfire assets:
  1) 01_textures_catalog.png          - Labeled catalog of all 11 items, 18 block textures, and 3 entity skins
  2) 02_3d_blocks_showcase.png        - True 3D isometric renders of all 6 custom block models (12 states)
  3) 03_3d_entities_showcase.png      - True 3D isometric renders of Soul Blaze, Cindered Skeleton & projectiles
  4) 04_crying_soul_tower_structure.png - True 3D textured voxel renders of the 13x19x13 crying_soul_tower.nbt

Uses standard system libraries only: numpy + libcairo + libpangocairo (zero pip deps).
"""
import ctypes
import ctypes.util
import gzip
import json
import math
import os
import struct
import tempfile
import zipfile
from pathlib import Path
import numpy as np

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src" / "main" / "resources"
ASSETS = RES / "assets" / "soulfire"
DATA = RES / "data" / "soulfire"
OUT_DIR = ROOT / "docs" / "showcase"
VANILLA_JAR = ROOT / "build" / "moddev" / "artifacts" / "neoforge-21.1.250-client-extra-aka-minecraft-resources.jar"

# ---------------------------------------------------------------------------
# Cairo + PangoCairo ctypes bindings (crisp Chinese/English typography & PNG IO)
# ---------------------------------------------------------------------------
libcairo = ctypes.CDLL(ctypes.util.find_library("cairo"))
libpango = ctypes.CDLL(ctypes.util.find_library("pango-1.0"))
libpc = ctypes.CDLL(ctypes.util.find_library("pangocairo-1.0"))
libgobj = ctypes.CDLL(ctypes.util.find_library("gobject-2.0"))

CAIRO_FORMAT_ARGB32 = 0
CAIRO_FILTER_NEAREST = 3
PANGO_ALIGN_LEFT = 0
PANGO_ALIGN_CENTER = 1

libcairo.cairo_image_surface_create.argtypes = [ctypes.c_int, ctypes.c_int, ctypes.c_int]
libcairo.cairo_image_surface_create.restype = ctypes.c_void_p
libcairo.cairo_image_surface_create_for_data.argtypes = [ctypes.c_void_p, ctypes.c_int, ctypes.c_int, ctypes.c_int, ctypes.c_int]
libcairo.cairo_image_surface_create_for_data.restype = ctypes.c_void_p
libcairo.cairo_image_surface_create_from_png.argtypes = [ctypes.c_char_p]
libcairo.cairo_image_surface_create_from_png.restype = ctypes.c_void_p
libcairo.cairo_image_surface_get_width.argtypes = [ctypes.c_void_p]
libcairo.cairo_image_surface_get_width.restype = ctypes.c_int
libcairo.cairo_image_surface_get_height.argtypes = [ctypes.c_void_p]
libcairo.cairo_image_surface_get_height.restype = ctypes.c_int
libcairo.cairo_image_surface_get_stride.argtypes = [ctypes.c_void_p]
libcairo.cairo_image_surface_get_stride.restype = ctypes.c_int
libcairo.cairo_image_surface_get_data.argtypes = [ctypes.c_void_p]
libcairo.cairo_image_surface_get_data.restype = ctypes.c_void_p
libcairo.cairo_surface_flush.argtypes = [ctypes.c_void_p]
libcairo.cairo_surface_mark_dirty.argtypes = [ctypes.c_void_p]
libcairo.cairo_surface_write_to_png.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
libcairo.cairo_surface_write_to_png.restype = ctypes.c_int
libcairo.cairo_surface_destroy.argtypes = [ctypes.c_void_p]

libcairo.cairo_create.argtypes = [ctypes.c_void_p]
libcairo.cairo_create.restype = ctypes.c_void_p
libcairo.cairo_destroy.argtypes = [ctypes.c_void_p]
libcairo.cairo_save.argtypes = [ctypes.c_void_p]
libcairo.cairo_restore.argtypes = [ctypes.c_void_p]
libcairo.cairo_set_source_rgba.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double]
libcairo.cairo_set_source_surface.argtypes = [ctypes.c_void_p, ctypes.c_void_p, ctypes.c_double, ctypes.c_double]
libcairo.cairo_get_source.argtypes = [ctypes.c_void_p]
libcairo.cairo_get_source.restype = ctypes.c_void_p
libcairo.cairo_pattern_set_filter.argtypes = [ctypes.c_void_p, ctypes.c_int]
libcairo.cairo_pattern_create_linear.argtypes = [ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double]
libcairo.cairo_pattern_create_linear.restype = ctypes.c_void_p
libcairo.cairo_pattern_add_color_stop_rgba.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double]
libcairo.cairo_set_source.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
libcairo.cairo_pattern_destroy.argtypes = [ctypes.c_void_p]
libcairo.cairo_paint.argtypes = [ctypes.c_void_p]
libcairo.cairo_rectangle.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double]
libcairo.cairo_fill.argtypes = [ctypes.c_void_p]
libcairo.cairo_fill_preserve.argtypes = [ctypes.c_void_p]
libcairo.cairo_stroke.argtypes = [ctypes.c_void_p]
libcairo.cairo_set_line_width.argtypes = [ctypes.c_void_p, ctypes.c_double]
libcairo.cairo_new_sub_path.argtypes = [ctypes.c_void_p]
libcairo.cairo_arc.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double, ctypes.c_double]
libcairo.cairo_close_path.argtypes = [ctypes.c_void_p]
libcairo.cairo_move_to.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double]
libcairo.cairo_line_to.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double]
libcairo.cairo_translate.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double]
libcairo.cairo_scale.argtypes = [ctypes.c_void_p, ctypes.c_double, ctypes.c_double]

libpc.pango_cairo_create_layout.argtypes = [ctypes.c_void_p]
libpc.pango_cairo_create_layout.restype = ctypes.c_void_p
libpc.pango_cairo_show_layout.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
libpango.pango_font_description_from_string.argtypes = [ctypes.c_char_p]
libpango.pango_font_description_from_string.restype = ctypes.c_void_p
libpango.pango_font_description_free.argtypes = [ctypes.c_void_p]
libpango.pango_layout_set_font_description.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
libpango.pango_layout_set_text.argtypes = [ctypes.c_void_p, ctypes.c_char_p, ctypes.c_int]
libpango.pango_layout_set_width.argtypes = [ctypes.c_void_p, ctypes.c_int]
libpango.pango_layout_set_wrap.argtypes = [ctypes.c_void_p, ctypes.c_int]
libpango.pango_layout_set_alignment.argtypes = [ctypes.c_void_p, ctypes.c_int]
libgobj.g_object_unref.argtypes = [ctypes.c_void_p]


def load_png_rgba(path: Path) -> np.ndarray:
    """Decode any PNG via libcairo -> straight RGBA uint8 (H, W, 4)."""
    surf = libcairo.cairo_image_surface_create_from_png(str(path).encode("utf-8"))
    w = libcairo.cairo_image_surface_get_width(surf)
    h = libcairo.cairo_image_surface_get_height(surf)
    stride = libcairo.cairo_image_surface_get_stride(surf)
    ptr = libcairo.cairo_image_surface_get_data(surf)
    buf = np.ctypeslib.as_array((ctypes.c_uint8 * (h * stride)).from_address(ptr)).copy()
    libcairo.cairo_surface_destroy(surf)
    arr = buf.reshape((h, stride))[:, : w * 4].reshape((h, w, 4))  # BGRA premul
    b = arr[:, :, 0].astype(np.float32)
    g = arr[:, :, 1].astype(np.float32)
    r = arr[:, :, 2].astype(np.float32)
    a = arr[:, :, 3].astype(np.float32)
    nz = a > 0
    r[nz] = np.clip(r[nz] * 255.0 / a[nz], 0, 255)
    g[nz] = np.clip(g[nz] * 255.0 / a[nz], 0, 255)
    b[nz] = np.clip(b[nz] * 255.0 / a[nz], 0, 255)
    return np.stack([r, g, b, a], axis=-1).astype(np.uint8)


class TextureBank:
    def __init__(self):
        self.cache = {}
        self.zf = zipfile.ZipFile(VANILLA_JAR) if VANILLA_JAR.exists() else None

    def get(self, key: str) -> np.ndarray:
        if key in self.cache:
            return self.cache[key]
        if key.startswith("soulfire:"):
            rel = key.split(":", 1)[1]
            p = ASSETS / "textures" / f"{rel}.png"
            img = load_png_rgba(p)
        elif key.startswith("minecraft:"):
            rel = key.split(":", 1)[1]
            img = self._load_vanilla(f"assets/minecraft/textures/{rel}.png")
        else:
            p = ASSETS / "textures" / f"{key}.png"
            img = load_png_rgba(p)
        # Animated vertical strips (e.g. soul_fire_0 16x512) -> take crisp first frame!
        if img.shape[0] > img.shape[1] and img.shape[1] == 16 and img.shape[0] % 16 == 0:
            img = img[:16, :16].copy()
        self.cache[key] = img
        return img

    def _load_vanilla(self, zip_path: str) -> np.ndarray:
        if self.zf and zip_path in self.zf.namelist():
            data = self.zf.read(zip_path)
            with tempfile.NamedTemporaryFile(suffix=".png", delete=False) as tf:
                tf.write(data)
                tmp = Path(tf.name)
            try:
                return load_png_rgba(tmp)
            finally:
                tmp.unlink(missing_ok=True)
        # Fallback solid magenta-cyan
        out = np.zeros((16, 16, 4), dtype=np.uint8)
        out[:, :] = (60, 210, 235, 255)
        return out


TEX = TextureBank()


# ---------------------------------------------------------------------------
# Cairo Canvas Helper
# ---------------------------------------------------------------------------
class Canvas:
    def __init__(self, w: int, h: int):
        self.w = w
        self.h = h
        self.surf = libcairo.cairo_image_surface_create(CAIRO_FORMAT_ARGB32, w, h)
        self.cr = libcairo.cairo_create(self.surf)
        # Dark obsidian-violet studio gradient backdrop
        pat = libcairo.cairo_pattern_create_linear(0, 0, w * 0.4, h)
        libcairo.cairo_pattern_add_color_stop_rgba(pat, 0.0, 0.055, 0.050, 0.095, 1.0)
        libcairo.cairo_pattern_add_color_stop_rgba(pat, 0.5, 0.078, 0.066, 0.130, 1.0)
        libcairo.cairo_pattern_add_color_stop_rgba(pat, 1.0, 0.045, 0.068, 0.105, 1.0)
        libcairo.cairo_set_source(self.cr, pat)
        libcairo.cairo_paint(self.cr)
        libcairo.cairo_pattern_destroy(pat)

    def rounded_rect(self, x, y, w, h, r, fill_rgba=None, stroke_rgba=None, lw=1.5):
        cr = self.cr
        libcairo.cairo_new_sub_path(cr)
        libcairo.cairo_arc(cr, x + w - r, y + r, r, -math.pi / 2, 0)
        libcairo.cairo_arc(cr, x + w - r, y + h - r, r, 0, math.pi / 2)
        libcairo.cairo_arc(cr, x + r, y + h - r, r, math.pi / 2, math.pi)
        libcairo.cairo_arc(cr, x + r, y + r, r, math.pi, 3 * math.pi / 2)
        libcairo.cairo_close_path(cr)
        if fill_rgba is not None:
            libcairo.cairo_set_source_rgba(cr, *fill_rgba)
            if stroke_rgba is not None:
                libcairo.cairo_fill_preserve(cr)
            else:
                libcairo.cairo_fill(cr)
        if stroke_rgba is not None:
            libcairo.cairo_set_source_rgba(cr, *stroke_rgba)
            libcairo.cairo_set_line_width(cr, lw)
            libcairo.cairo_stroke(cr)

    def draw_text(self, text: str, x: float, y: float, font: str, rgba, width: int = -1, center: bool = False):
        cr = self.cr
        libcairo.cairo_save(cr)
        libcairo.cairo_set_source_rgba(cr, *rgba)
        layout = libpc.pango_cairo_create_layout(cr)
        fd = libpango.pango_font_description_from_string(font.encode("utf-8"))
        libpango.pango_layout_set_font_description(layout, fd)
        if width > 0:
            libpango.pango_layout_set_width(layout, int(width * 1024))
            libpango.pango_layout_set_wrap(layout, 2)  # PANGO_WRAP_WORD_CHAR (never overflows card!)
        if center:
            libpango.pango_layout_set_alignment(layout, PANGO_ALIGN_CENTER)
        b = text.encode("utf-8")
        libpango.pango_layout_set_text(layout, b, len(b))
        libcairo.cairo_move_to(cr, x, y)
        libpc.pango_cairo_show_layout(cr, layout)
        libpango.pango_font_description_free(fd)
        libgobj.g_object_unref(layout)
        libcairo.cairo_restore(cr)

    def draw_header(self, title: str, subtitle: str):
        # Top accent glow line
        pat = libcairo.cairo_pattern_create_linear(40, 0, self.w - 40, 0)
        libcairo.cairo_pattern_add_color_stop_rgba(pat, 0.0, 0.286, 0.941, 1.0, 0.95)
        libcairo.cairo_pattern_add_color_stop_rgba(pat, 0.5, 0.608, 0.259, 0.910, 0.95)
        libcairo.cairo_pattern_add_color_stop_rgba(pat, 1.0, 0.286, 0.941, 1.0, 0.2)
        libcairo.cairo_set_source(self.cr, pat)
        libcairo.cairo_rectangle(self.cr, 40, 96, self.w - 80, 3)
        libcairo.cairo_fill(self.cr)
        libcairo.cairo_pattern_destroy(pat)

        self.draw_text(title, 44, 24, "WenQuanYi Zen Hei Bold 26", (0.88, 0.98, 1.0, 1.0))
        self.draw_text(subtitle, 44, 62, "WenQuanYi Zen Hei 13", (0.66, 0.72, 0.84, 1.0))
        self.draw_text("Minecraft 1.21.1 · NeoForge · v1.0.0", self.w - 380, 36, "Lato Bold 13", (0.42, 0.88, 0.98, 0.9), width=336, center=False)

    def blit_rgba(self, rgba: np.ndarray, x: int, y: int, scale: float = 1.0, nearest: bool = True):
        """Composite straight-RGBA uint8 numpy array onto Cairo surface."""
        h, w, _ = rgba.shape
        # Convert RGBA -> premultiplied BGRA for Cairo ARGB32
        a = rgba[:, :, 3:4].astype(np.float32) / 255.0
        bgra = np.empty((h, w, 4), dtype=np.uint8)
        bgra[:, :, 0] = np.clip(rgba[:, :, 2] * a[:, :, 0], 0, 255).astype(np.uint8)
        bgra[:, :, 1] = np.clip(rgba[:, :, 1] * a[:, :, 0], 0, 255).astype(np.uint8)
        bgra[:, :, 2] = np.clip(rgba[:, :, 0] * a[:, :, 0], 0, 255).astype(np.uint8)
        bgra[:, :, 3] = rgba[:, :, 3]
        bgra = np.ascontiguousarray(bgra)

        img_surf = libcairo.cairo_image_surface_create_for_data(
            bgra.ctypes.data, CAIRO_FORMAT_ARGB32, w, h, w * 4
        )
        libcairo.cairo_save(self.cr)
        libcairo.cairo_translate(self.cr, x, y)
        if scale != 1.0:
            libcairo.cairo_scale(self.cr, scale, scale)
        libcairo.cairo_set_source_surface(self.cr, img_surf, 0, 0)
        if nearest:
            libcairo.cairo_pattern_set_filter(libcairo.cairo_get_source(self.cr), CAIRO_FILTER_NEAREST)
        libcairo.cairo_paint(self.cr)
        libcairo.cairo_restore(self.cr)
        libcairo.cairo_surface_destroy(img_surf)

    def save(self, path: Path):
        path.parent.mkdir(parents=True, exist_ok=True)
        libcairo.cairo_surface_flush(self.surf)
        libcairo.cairo_surface_write_to_png(self.surf, str(path).encode("utf-8"))
        libcairo.cairo_destroy(self.cr)
        libcairo.cairo_surface_destroy(self.surf)
        print(f"Saved {path} ({self.w}x{self.h})")


# ---------------------------------------------------------------------------
# Fast Vectorized Z-Buffered 3D Textured Isometric Renderer (NumPy)
# ---------------------------------------------------------------------------
class IsoRenderer:
    def __init__(self, width: int, height: int, yaw_deg: float = 42.0, pitch_deg: float = 28.0, scale: float = 12.0, center=(8.0, 8.0, 8.0)):
        self.w = width
        self.h = height
        self.color = np.zeros((height, width, 4), dtype=np.float32)
        self.zbuf = np.full((height, width), -1e9, dtype=np.float32)
        self.center = np.array(center, dtype=np.float32)
        self.scale = float(scale)

        yr = math.radians(yaw_deg)
        pr = math.radians(pitch_deg)
        cy, sy = math.cos(yr), math.sin(yr)
        cp, sp = math.cos(pr), math.sin(pr)
        # Rotate Y (yaw) then X (pitch)
        ry = np.array([[cy, 0, -sy], [0, 1, 0], [sy, 0, cy]], dtype=np.float32)
        rx = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]], dtype=np.float32)
        self.rot = rx @ ry
        self.light_dir = np.array([0.38, 0.85, 0.42], dtype=np.float32)
        self.light_dir /= np.linalg.norm(self.light_dir)

    def project(self, pts: np.ndarray) -> np.ndarray:
        """pts: (N, 3) -> returns (N, 3) where [:,0]=sx, [:,1]=sy, [:,2]=depth (larger = closer)."""
        p = (pts - self.center) @ self.rot.T
        sx = self.w * 0.5 + p[:, 0] * self.scale
        sy = self.h * 0.54 - p[:, 1] * self.scale
        sz = p[:, 2]
        return np.stack([sx, sy, sz], axis=-1)

    def draw_quad(self, verts3d: np.ndarray, uvs: np.ndarray, tex: np.ndarray, shade: bool = True,
                  double_sided: bool = False, alpha_blend: bool = False, tint=(1.0, 1.0, 1.0, 1.0),
                  emissive_boost: float = 1.0):
        """verts3d: (4,3), uvs: (4,2) in pixel coords [0..texW, 0..texH]."""
        # World face normal
        v0, v1, v2 = verts3d[0], verts3d[1], verts3d[2]
        n = np.cross(v1 - v0, v2 - v0)
        nlen = np.linalg.norm(n)
        if nlen < 1e-6:
            return
        n = n / nlen

        proj = self.project(verts3d)
        # Backface cull in screen space
        e1 = proj[1, :2] - proj[0, :2]
        e2 = proj[2, :2] - proj[0, :2]
        area2 = e1[0] * e2[1] - e1[1] * e2[0]
        if not double_sided and area2 > 0:  # Y-down screen space: CCW in 3D projects to negative area2
            return

        if shade:
            # Minecraft-like crisp directional shading
            ndotl = float(np.dot(n, self.light_dir))
            if abs(n[1]) > 0.7:
                lit = 1.0 if n[1] > 0 else 0.55
            elif abs(n[2]) > 0.7:
                lit = 0.86 if n[2] > 0 else 0.78
            else:
                lit = 0.74 if n[0] > 0 else 0.66
            lit = 0.72 * lit + 0.28 * (0.65 + 0.35 * max(0.0, ndotl))
        else:
            lit = 1.0 * emissive_boost

        self._draw_tri(proj[[0, 1, 2]], uvs[[0, 1, 2]], tex, lit, alpha_blend, tint)
        self._draw_tri(proj[[0, 2, 3]], uvs[[0, 2, 3]], tex, lit, alpha_blend, tint)

    def _draw_tri(self, p: np.ndarray, uv: np.ndarray, tex: np.ndarray, lit: float, alpha_blend: bool, tint):
        x0, y0, z0 = p[0]
        x1, y1, z1 = p[1]
        x2, y2, z2 = p[2]

        min_x = max(0, int(math.floor(min(x0, x1, x2))))
        max_x = min(self.w - 1, int(math.ceil(max(x0, x1, x2))))
        min_y = max(0, int(math.floor(min(y0, y1, y2))))
        max_y = min(self.h - 1, int(math.ceil(max(y0, y1, y2))))
        if min_x > max_x or min_y > max_y:
            return

        denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
        if abs(denom) < 1e-6:
            return

        xs = np.arange(min_x, max_x + 1, dtype=np.float32) + 0.5
        ys = np.arange(min_y, max_y + 1, dtype=np.float32) + 0.5
        gx, gy = np.meshgrid(xs, ys)

        w0 = ((y1 - y2) * (gx - x2) + (x2 - x1) * (gy - y2)) / denom
        w1 = ((y2 - y0) * (gx - x2) + (x0 - x2) * (gy - y2)) / denom
        w2 = 1.0 - w0 - w1
        inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
        if not np.any(inside):
            return

        z = w0 * z0 + w1 * z1 + w2 * z2
        z_slice = self.zbuf[min_y : max_y + 1, min_x : max_x + 1]
        vis = inside & (z > z_slice)
        if not np.any(vis):
            return

        th, tw, _ = tex.shape
        u = w0[vis] * uv[0, 0] + w1[vis] * uv[1, 0] + w2[vis] * uv[2, 0]
        v = w0[vis] * uv[0, 1] + w1[vis] * uv[1, 1] + w2[vis] * uv[2, 1]
        ui = np.clip(np.floor(u).astype(np.int32), 0, tw - 1)
        vi = np.clip(np.floor(v).astype(np.int32), 0, th - 1)

        samples = tex[vi, ui].astype(np.float32)
        alpha = samples[:, 3] * tint[3]

        if not alpha_blend:
            opaque = alpha >= 128.0
            if not np.any(opaque):
                return
            vy, vx = np.nonzero(vis)
            vy = vy[opaque] + min_y
            vx = vx[opaque] + min_x
            s = samples[opaque]
            self.zbuf[vy, vx] = z[vis][opaque]
            self.color[vy, vx, 0] = np.clip(s[:, 0] * lit * tint[0], 0, 255)
            self.color[vy, vx, 1] = np.clip(s[:, 1] * lit * tint[1], 0, 255)
            self.color[vy, vx, 2] = np.clip(s[:, 2] * lit * tint[2], 0, 255)
            self.color[vy, vx, 3] = 255.0
        else:
            keep = alpha > 4.0
            if not np.any(keep):
                return
            vy, vx = np.nonzero(vis)
            vy = vy[keep] + min_y
            vx = vx[keep] + min_x
            s = samples[keep]
            sa = (alpha[keep] / 255.0)[:, None]
            dst = self.color[vy, vx]
            da = dst[:, 3:4] / 255.0
            out_a = sa + da * (1.0 - sa)
            rgb = np.stack([
                np.clip(s[:, 0] * lit * tint[0], 0, 255),
                np.clip(s[:, 1] * lit * tint[1], 0, 255),
                np.clip(s[:, 2] * lit * tint[2], 0, 255),
            ], axis=-1)
            safe_a = np.maximum(out_a, 1e-4)
            self.color[vy, vx, :3] = np.clip((rgb * sa + dst[:, :3] * da * (1.0 - sa)) / safe_a, 0, 255)
            self.color[vy, vx, 3] = np.clip(out_a[:, 0] * 255.0, 0, 255)

    def draw_box(self, f, t, face_specs, rotation=None, shade=True, double_sided=False, alpha_blend=False):
        """
        Render a Minecraft JSON cuboid from `f=[x0,y0,z0]` to `t=[x1,y1,z1]`.
        face_specs: dict face_name -> (tex_ndarray, uv_4_coords_or_None)
        """
        x0, y0, z0 = f
        x1, y1, z1 = t
        # Outward CCW vertex ordering for all 6 Minecraft faces (+X East, +Y Up, +Z South)
        # Vertices ordered: Top-Left, Bottom-Left, Bottom-Right, Top-Right matching MC UV [u1,v1,u2,v2]
        faces_verts = {
            "north": np.array([[x1, y1, z0], [x1, y0, z0], [x0, y0, z0], [x0, y1, z0]], dtype=np.float32),
            "south": np.array([[x0, y1, z1], [x0, y0, z1], [x1, y0, z1], [x1, y1, z1]], dtype=np.float32),
            "west":  np.array([[x0, y1, z0], [x0, y0, z0], [x0, y0, z1], [x0, y1, z1]], dtype=np.float32),
            "east":  np.array([[x1, y1, z1], [x1, y0, z1], [x1, y0, z0], [x1, y1, z0]], dtype=np.float32),
            "up":    np.array([[x0, y1, z0], [x0, y1, z1], [x1, y1, z1], [x1, y1, z0]], dtype=np.float32),
            "down":  np.array([[x0, y0, z1], [x0, y0, z0], [x1, y0, z0], [x1, y0, z1]], dtype=np.float32),
        }

        rot_m = None
        origin = None
        if rotation is not None:
            origin = np.array(rotation["origin"], dtype=np.float32)
            ang = math.radians(rotation["angle"])
            c, s = math.cos(ang), math.sin(ang)
            ax = rotation["axis"]
            if ax == "x":
                rot_m = np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float32)
            elif ax == "y":
                rot_m = np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float32)
            else:
                rot_m = np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float32)

        for fname, (tex, uv_rect) in face_specs.items():
            if fname not in faces_verts:
                continue
            verts = faces_verts[fname].copy()
            if rot_m is not None:
                verts = (verts - origin) @ rot_m.T + origin
            th, tw, _ = tex.shape
            if uv_rect is None:
                u1, v1, u2, v2 = 0.0, 0.0, float(tw), float(th)
            else:
                u1, v1, u2, v2 = uv_rect
            uvs = np.array([[u1, v1], [u1, v2], [u2, v2], [u2, v1]], dtype=np.float32)
            self.draw_quad(verts, uvs, tex, shade=shade, double_sided=double_sided, alpha_blend=alpha_blend)

    def to_rgba(self) -> np.ndarray:
        return np.clip(self.color, 0, 255).astype(np.uint8)


def resolve_tex(tex_map: dict, ref: str) -> str:
    seen = set()
    cur = ref
    while cur.startswith("#") and cur not in seen:
        seen.add(cur)
        cur = tex_map[cur[1:]]
    return cur


def render_mc_block_models(model_names, size=340, yaw_deg=40.0, pitch_deg=28.0, scale=11.0, center=(8.0, 9.0, 8.0),
                           extra_offset=(0, 0, 0)):
    """Load one or more real Soulfire block JSON models and render them together in 3D isometric!"""
    r = IsoRenderer(size, size, yaw_deg=yaw_deg, pitch_deg=pitch_deg, scale=scale, center=center)
    ox, oy, oz = extra_offset
    for mname in model_names:
        mpath = ASSETS / "models" / "block" / f"{mname}.json"
        m = json.loads(mpath.read_text(encoding="utf-8"))
        tmap = m.get("textures", {})
        is_cutout = m.get("render_type") == "minecraft:cutout"
        if m.get("parent") == "minecraft:block/cube_all":
            tkey = resolve_tex(tmap, "#all")
            tex = TEX.get(tkey)
            fspecs = {fn: (tex, (0, 0, 16, 16)) for fn in ("north", "south", "east", "west", "up", "down")}
            r.draw_box([0 + ox, 0 + oy, 0 + oz], [16 + ox, 16 + oy, 16 + oz], fspecs, shade=True)
            continue

        for elem in m.get("elements", []):
            f = [elem["from"][0] + ox, elem["from"][1] + oy, elem["from"][2] + oz]
            t = [elem["to"][0] + ox, elem["to"][1] + oy, elem["to"][2] + oz]
            shade = elem.get("shade", True)
            rot = elem.get("rotation")
            if rot is not None:
                rot = {
                    "origin": [rot["origin"][0] + ox, rot["origin"][1] + oy, rot["origin"][2] + oz],
                    "axis": rot["axis"],
                    "angle": rot["angle"],
                }
            fspecs = {}
            for fn, fobj in elem.get("faces", {}).items():
                tkey = resolve_tex(tmap, fobj["texture"])
                tex = TEX.get(tkey)
                uv = fobj.get("uv", [0, 0, 16, 16])
                fspecs[fn] = (tex, (uv[0], uv[1], uv[2], uv[3]))
            r.draw_box(f, t, fspecs, rotation=rot, shade=shade, double_sided=is_cutout)
    return r.to_rgba()


def draw_mc_entity_box(r: IsoRenderer, tex: np.ndarray, pos_from, size_whd, uv_origin, rotation=None, shade=True):
    """Draw a standard Minecraft Entity Model box (exact vanilla cube UV unwrap!)."""
    u, v = uv_origin
    W, H, D = size_whd
    x0, y0, z0 = pos_from
    x1, y1, z1 = x0 + W, y0 + H, z0 + D
    # Exact Minecraft entity cube UV layout:
    # top (up):    [u+D, v, u+D+W, v+D]
    # bottom:      [u+D+W, v, u+D+2W, v+D]
    # right(west): [u, v+D, u+D, v+D+H]
    # front(north):[u+D, v+D, u+D+W, v+D+H]
    # left(east):  [u+D+W, v+D, u+2D+W, v+D+H]
    # back(south): [u+2D+W, v+D, u+2D+2W, v+D+H]
    fspecs = {
        "up":    (tex, (u + D, v, u + D + W, v + D)),
        "down":  (tex, (u + D + W, v, u + D + 2 * W, v + D)),
        "west":  (tex, (u, v + D, u + D, v + D + H)),
        "north": (tex, (u + D, v + D, u + D + W, v + D + H)),
        "east":  (tex, (u + D + W, v + D, u + 2 * D + W, v + D + H)),
        "south": (tex, (u + 2 * D + W, v + D, u + 2 * D + 2 * W, v + D + H)),
    }
    r.draw_box([x0, y0, z0], [x1, y1, z1], fspecs, rotation=rotation, shade=shade)


# ---------------------------------------------------------------------------
# Sheet 1: Complete 2D Texture Catalog (Items + Block Textures + Entity Skins)
# ---------------------------------------------------------------------------
def build_sheet_1_textures():
    cv = Canvas(1800, 1440)
    cv.draw_header(
        "Soulfire (魂焰) · 资产参考图 01 — 全部像素贴图总览",
        "10 项道具贴图 · 18 项方块贴图（含 4 项 .mcmeta 动态帧）· 4 套实体贴图（含不灭枯骨自发光 EyesLayer）"
    )

    # Section A: 10 Items (no food items)
    cv.draw_text("一、物品与工具贴图 (Items — 16×16 RGBA)", 44, 114, "WenQuanYi Zen Hei Bold 18", (0.35, 0.94, 1.0, 1.0))
    items = [
        ("soul_blaze_rod", "灵魂烈焰棒", "核心材料 / 铁砧附魔升级催化"),
        ("soul_blaze_powder", "灵魂烈焰粉", "泣魂碑充能 / 灵魂火合成"),
        ("crying_soul_crystal", "泣魂晶", "紫泪淬火结晶 / 镇魂药水催化"),
        ("soul_ember_dust", "余魂微尘", "净化掉落 / 酿造灵视药水"),
        ("soul_staff", "招魂权杖", "右键火球 / 9格视野魂焰迸裂"),
        ("soul_lantern_item", "招魂提灯", "自动吸取余魂 / 副手联动权杖"),
        ("soul_flint_and_steel", "灵魂打火石", "点燃魂火 / 直接施加魂燃"),
        ("soul_fire_charge", "灵魂火焰弹", "右键直抛 / 不破坏方块"),
        ("soul_flare_rocket", "灵魂烟花侦察弹", "升空爆环 / 32格敌怪发光"),
        ("eye_of_soul", "引魂之眼", "寻泣魂塔 / 废弃传送门 / 回响寻尸"),
    ]
    cols = 5
    cw, ch = 330, 166
    gx, gy = 15, 14
    sx, sy = 44, 148
    for i, (tid, zh, desc) in enumerate(items):
        row, col = divmod(i, cols)
        x = sx + col * (cw + gx)
        y = sy + row * (ch + gy)
        cv.rounded_rect(x, y, cw, ch, 12, fill_rgba=(0.11, 0.10, 0.17, 0.92), stroke_rgba=(0.28, 0.72, 0.88, 0.35), lw=1.3)
        cv.rounded_rect(x + 14, y + 14, 108, 108, 8, fill_rgba=(0.06, 0.06, 0.10, 0.95), stroke_rgba=(0.45, 0.30, 0.65, 0.35), lw=1.0)
        img = TEX.get(f"soulfire:item/{tid}")
        cv.blit_rgba(img, x + 20, y + 20, scale=6.0, nearest=True)
        cv.draw_text(zh, x + 132, y + 18, "WenQuanYi Zen Hei Bold 13", (0.94, 0.98, 1.0, 1.0), width=186)
        cv.draw_text(tid, x + 132, y + 46, "DejaVu Sans Mono 7.8", (0.48, 0.88, 0.98, 0.95), width=186)
        cv.draw_text(desc, x + 132, y + 72, "WenQuanYi Zen Hei 11", (0.72, 0.76, 0.86, 0.95), width=186)

    # Section B: 18 Block Textures
    by0 = 515
    cv.draw_text("二、方块贴图 (Block Textures — 16×16 RGBA)", 44, by0, "WenQuanYi Zen Hei Bold 18", (0.76, 0.56, 1.0, 1.0))
    blocks = [
        ("soul_anchor_side", "泣魂碑·侧面"),
        ("soul_anchor_top", "泣魂碑·顶盆"),
        ("soul_anchor_bottom", "泣魂碑·底座"),
        ("soul_anchor_charge", "泣魂碑·充能晶柱"),
        ("soul_anchor_soul_core", "泣魂碑·封魂核心"),
        ("soul_brazier_side", "泣曜火盆·外壁"),
        ("soul_brazier_top", "泣曜火盆·余烬床"),
        ("soul_brazier_bottom", "泣曜火盆·底基"),
        ("soul_brazier_crystal", "泣曜火盆·晶簇"),
        ("soul_flame_vent_front", "喷射口·待机喷嘴"),
        ("soul_flame_vent_front_active", "喷射口·激活炽亮"),
        ("soul_flame_vent_side", "喷射口·玄武岩壳"),
        ("soul_flame_vent_back", "喷射口·红石输入"),
        ("soul_sensor_lantern", "窥魂灯·休眠态"),
        ("soul_sensor_lantern_lit", "窥魂灯·亮起态"),
        ("soul_rod", "魂焰长烛·柱体"),
        ("soul_runed_obsidian", "魂纹黑曜石·紫泪"),
        ("soul_runed_obsidian_activated", "魂纹黑曜石·蓝焰"),
    ]
    bcols = 6
    bcw, bch = 274, 114
    for i, (tid, zh) in enumerate(blocks):
        row, col = divmod(i, bcols)
        x = 44 + col * (bcw + 14)
        y = by0 + 34 + row * (bch + 12)
        cv.rounded_rect(x, y, bcw, bch, 10, fill_rgba=(0.11, 0.10, 0.17, 0.92), stroke_rgba=(0.56, 0.34, 0.88, 0.35), lw=1.2)
        cv.rounded_rect(x + 12, y + 17, 80, 80, 6, fill_rgba=(0.06, 0.06, 0.10, 0.95))
        img = TEX.get(f"soulfire:block/{tid}")
        cv.blit_rgba(img, x + 12, y + 17, scale=5.0, nearest=True)
        cv.draw_text(zh, x + 102, y + 24, "WenQuanYi Zen Hei Bold 12.5", (0.94, 0.96, 1.0, 1.0), width=162)
        cv.draw_text(tid, x + 102, y + 54, "DejaVu Sans Mono 6.8", (0.64, 0.78, 0.95, 0.92), width=162)

    # Section C: 3 Entity Textures
    ey0 = 945
    cv.draw_text("三、实体贴图 UV 展开 (Entity Skins — 原版 Blaze / Skeleton 精确 UV 对齐)", 44, ey0, "WenQuanYi Zen Hei Bold 18", (0.35, 0.94, 1.0, 1.0))
    # Soul Blaze 64x32
    cv.rounded_rect(44, ey0 + 36, 590, 290, 12, fill_rgba=(0.11, 0.10, 0.17, 0.92), stroke_rgba=(0.28, 0.82, 0.95, 0.45), lw=1.4)
    cv.rounded_rect(64, ey0 + 72, 384, 192, 8, fill_rgba=(0.06, 0.06, 0.10, 0.95))
    cv.blit_rgba(TEX.get("soulfire:entity/soul_blaze"), 64, ey0 + 72, scale=6.0, nearest=True)
    cv.draw_text("灵魂烈焰人\nsoul_blaze.png\n64×32 UV\n\n焦黑黑曜石颅骨\n+ 幽蓝双瞳\n+ 蓝紫烈焰棒", 464, ey0 + 68, "WenQuanYi Zen Hei 12", (0.86, 0.94, 1.0, 1.0), width=158)

    # Cindered Skeleton 64x32
    cv.rounded_rect(654, ey0 + 36, 590, 290, 12, fill_rgba=(0.11, 0.10, 0.17, 0.92), stroke_rgba=(0.28, 0.82, 0.95, 0.45), lw=1.4)
    cv.rounded_rect(674, ey0 + 72, 384, 192, 8, fill_rgba=(0.06, 0.06, 0.10, 0.95))
    cv.blit_rgba(TEX.get("soulfire:entity/cindered_skeleton"), 674, ey0 + 72, scale=6.0, nearest=True)
    cv.draw_text("不灭枯骨\ncindered_skeleton\n64×32 UV\n\n焦灰炭化骨骼\n+ 自发光 EyesLayer\n+ 魂焰核心肋骨", 1074, ey0 + 68, "WenQuanYi Zen Hei 12", (0.86, 0.94, 1.0, 1.0), width=158)

    # Soul Ember 16x16
    cv.rounded_rect(1264, ey0 + 36, 492, 290, 12, fill_rgba=(0.11, 0.10, 0.17, 0.92), stroke_rgba=(0.60, 0.35, 0.92, 0.45), lw=1.4)
    cv.rounded_rect(1292, ey0 + 64, 192, 192, 10, fill_rgba=(0.05, 0.06, 0.10, 0.95))
    cv.blit_rgba(TEX.get("soulfire:entity/soul_ember"), 1292, ey0 + 64, scale=12.0, nearest=True)
    cv.draw_text("余魂微粒 (Soul Ember)\nsoul_ember.png · 16×16\n\n击杀魂燃敌人飘出的幽蓝鬼火微粒，自动飞向 16 格内未满充能的泣魂碑、泣曜火盆或手持招魂提灯的玩家。", 1502, ey0 + 68, "WenQuanYi Zen Hei 13", (0.86, 0.94, 1.0, 1.0), width=238)

    # Footer palette swatch bar
    fy = 1310
    cv.rounded_rect(44, fy, 1712, 92, 12, fill_rgba=(0.10, 0.09, 0.16, 0.92), stroke_rgba=(0.35, 0.45, 0.65, 0.35), lw=1.2)
    cv.draw_text("统一视觉色板 (Palette)", 66, fy + 16, "WenQuanYi Zen Hei Bold 14", (0.90, 0.95, 1.0, 1.0))
    swatches = [
        ("#C4FFFF", "魂火高光", (196, 255, 255)),
        ("#49F0FF", "幽蓝主焰", (73, 240, 255)),
        ("#1CB6D6", "深青中调", (28, 182, 214)),
        ("#E19BFF", "紫泪高光", (225, 155, 255)),
        ("#9B42E8", "哭曜紫泪", (155, 66, 232)),
        ("#591D94", "深紫暗纹", (89, 29, 148)),
        ("#3D3B47", "玄武石光", (61, 59, 71)),
        ("#14101C", "黑曜石底", (20, 16, 28)),
    ]
    for idx, (hx, nm, (rr, gg, bb)) in enumerate(swatches):
        sx0 = 280 + idx * 176
        cv.rounded_rect(sx0, fy + 18, 42, 42, 6, fill_rgba=(rr / 255, gg / 255, bb / 255, 1.0), stroke_rgba=(1, 1, 1, 0.25), lw=1)
        cv.draw_text(nm, sx0 + 50, fy + 18, "WenQuanYi Zen Hei Bold 12", (0.92, 0.95, 1.0, 1.0))
        cv.draw_text(hx, sx0 + 50, fy + 40, "DejaVu Sans Mono 10", (0.65, 0.72, 0.85, 1.0))

    cv.save(OUT_DIR / "01_textures_catalog.png")


# ---------------------------------------------------------------------------
# Sheet 2: True 3D Isometric Renders of ALL 6 Custom Blocks (12 States)
# ---------------------------------------------------------------------------
def build_sheet_2_3d_blocks():
    cv = Canvas(1800, 1340)
    cv.draw_header(
        "Soulfire (魂焰) · 资产参考图 02 — 全定制 3D 方块模型状态实机渲染",
        "直接解析全部 18 份 models/block/*.json 与真实像素贴图进行 Z-Buffer 3D 等轴测光栅化（含原版 soul_fire_0/1 火焰层）"
    )

    cards = [
        ("泣魂碑 · 未充能 (0/4)", "soul_anchor [charges=0]", ["soul_anchor_base"], 40, 27, 10.5, (8, 8.5, 8)),
        ("泣魂碑 · 满充能 (4/4)", "soul_anchor [charges=4]",
         ["soul_anchor_base", "soul_anchor_charge_1", "soul_anchor_charge_2", "soul_anchor_charge_3", "soul_anchor_charge_4"],
         40, 27, 10.5, (8, 8.5, 8)),
        ("泣魂碑 · 封存玩家魂魄", "soul_anchor [has_soul=true]",
         ["soul_anchor_base", "soul_anchor_charge_1", "soul_anchor_charge_2", "soul_anchor_charge_3", "soul_anchor_charge_4", "soul_anchor_soul_orb"],
         40, 25, 9.2, (8, 10.8, 8)),
        ("泣曜火盆 · 熄灭基座", "soul_brazier [lit=false]", ["soul_brazier_base"], 42, 28, 10.5, (8, 7.5, 8)),

        ("泣曜火盆 · 点燃魂焰", "soul_brazier [lit=true]", ["soul_brazier_base", "soul_brazier_flame"], 42, 26, 9.5, (8, 10.0, 8)),
        ("泣曜火盆 · 凝结泣魂晶簇", "soul_brazier [lit=true, has_crystal=true]",
         ["soul_brazier_base", "soul_brazier_flame", "soul_brazier_crystal"], 42, 26, 9.5, (8, 10.0, 8)),
        ("灵魂火喷射口 · 待机 OFF", "soul_flame_vent [powered=false]", ["soul_flame_vent"], 156, 24, 10.5, (8, 8.0, 8)),
        ("灵魂火喷射口 · 激活 ON", "soul_flame_vent [powered=true]", ["soul_flame_vent_active"], 156, 24, 10.5, (8, 8.0, 8)),

        ("窥魂灯 · 放置休眠", "soul_sensor_lantern [lit=false]", ["soul_sensor_lantern"], 38, 25, 13.0, (8, 7.0, 8)),
        ("窥魂灯 · 探测亮起 / 悬挂", "soul_sensor_lantern [hanging=true, lit=true]", ["soul_sensor_lantern_hanging_lit"], 38, 22, 12.2, (8, 8.8, 8)),
        ("魂焰长烛 · 3D 槽纹光柱", "soul_rod [facing=up]", ["soul_rod"], 40, 24, 11.8, (8, 8.2, 8)),
        ("流泪魂纹黑曜石 · 双态对比", "soul_runed_obsidian (OFF → ON)", None, 40, 27, 10.0, (8, 8.0, 8)),
    ]

    cols = 4
    cw, ch = 414, 376
    gx, gy = 18, 18
    sx, sy = 44, 122

    for i, (title, sub, models, yaw, pitch, sc, ctr) in enumerate(cards):
        row, col = divmod(i, cols)
        x = sx + col * (cw + gx)
        y = sy + row * (ch + gy)
        cv.rounded_rect(x, y, cw, ch, 14, fill_rgba=(0.105, 0.098, 0.165, 0.94), stroke_rgba=(0.30, 0.78, 0.94, 0.42), lw=1.4)
        # Render pedestal backdrop
        cv.rounded_rect(x + 14, y + 14, cw - 28, 286, 10, fill_rgba=(0.058, 0.055, 0.095, 0.96), stroke_rgba=(0.48, 0.28, 0.76, 0.28), lw=1.0)

        if models is not None:
            img = render_mc_block_models(models, size=280, yaw_deg=yaw, pitch_deg=pitch, scale=sc, center=ctr)
            cv.blit_rgba(img, x + (cw - 280) // 2, y + 17, scale=1.0, nearest=False)
        else:
            # Dual state comparison for Soul Runed Obsidian
            img_off = render_mc_block_models(["soul_runed_obsidian"], size=186, yaw_deg=40, pitch_deg=27, scale=6.6, center=(8, 8, 8))
            img_on = render_mc_block_models(["soul_runed_obsidian_activated"], size=186, yaw_deg=40, pitch_deg=27, scale=6.6, center=(8, 8, 8))
            cv.blit_rgba(img_off, x + 22, y + 60, scale=1.0, nearest=False)
            cv.blit_rgba(img_on, x + 206, y + 60, scale=1.0, nearest=False)
            cv.draw_text("OFF 紫泪", x + 22, y + 252, "WenQuanYi Zen Hei Bold 12", (0.82, 0.56, 1.0, 1.0), width=186, center=True)
            cv.draw_text("ON 蓝焰", x + 206, y + 252, "WenQuanYi Zen Hei Bold 12", (0.35, 0.95, 1.0, 1.0), width=186, center=True)

        cv.draw_text(title, x + 16, y + 312, "WenQuanYi Zen Hei Bold 15", (0.94, 0.98, 1.0, 1.0), width=cw - 32, center=True)
        cv.draw_text(sub, x + 16, y + 340, "DejaVu Sans Mono 10", (0.52, 0.86, 0.98, 0.92), width=cw - 32, center=True)

    cv.save(OUT_DIR / "02_3d_blocks_showcase.png")


# ---------------------------------------------------------------------------
# Sheet 3: True 3D Isometric Renders of Custom Entities & Projectiles
# ---------------------------------------------------------------------------
def render_soul_blaze_3d(shielded=True, size=340, yaw_deg=145.0):
    tex = TEX.get("soulfire:entity/soul_blaze")
    r = IsoRenderer(size, size, yaw_deg=yaw_deg, pitch_deg=20.0, scale=8.2, center=(0, 14, 0))
    # Head (8x8x8)
    draw_mc_entity_box(r, tex, (-4, 20, -4), (8, 8, 8), (0, 0), shade=False)
    # 12 vanilla BlazeModel rods in 3 concentric tiers
    rings = [
        (4, 9.0, 18.0, 0.3),
        (4, 7.0, 12.0, 0.8),
        (4, 5.0, 5.0, 1.3),
    ]
    for count, rad, y_base, phase in rings:
        for i in range(count):
            ang = phase + i * (math.pi * 2.0 / count)
            rx = math.cos(ang) * rad - 1.0
            rz = math.sin(ang) * rad - 1.0
            ry = y_base + math.sin(ang * 2.0) * 1.4
            draw_mc_entity_box(r, tex, (rx, ry, rz), (2, 8, 2), (0, 16), shade=False)

    # Orbiting cyan-violet Soul Shield halo (rendered with alpha blend)
    if shielded:
        shield_tex = np.zeros((4, 4, 4), dtype=np.uint8)
        shield_tex[:2, :] = (73, 240, 255, 165)
        shield_tex[2:, :] = (155, 66, 232, 165)
        segs = 18
        rad = 13.5
        y0, y1 = 13.0, 17.0
        for i in range(segs):
            a0 = i * (2 * math.pi / segs)
            a1 = (i + 1) * (2 * math.pi / segs)
            verts = np.array([
                [math.cos(a0) * rad, y1, math.sin(a0) * rad],
                [math.cos(a0) * rad, y0, math.sin(a0) * rad],
                [math.cos(a1) * rad, y0, math.sin(a1) * rad],
                [math.cos(a1) * rad, y1, math.sin(a1) * rad],
            ], dtype=np.float32)
            uvs = np.array([[0, 0], [0, 4], [4, 4], [4, 0]], dtype=np.float32)
            r.draw_quad(verts, uvs, shield_tex, shade=False, double_sided=True, alpha_blend=True)
    return r.to_rgba()


def render_cindered_skeleton_3d(ash_pile=False, size=340, yaw_deg=148.0):
    tex = TEX.get("soulfire:entity/cindered_skeleton")
    eyes_tex = TEX.get("soulfire:entity/cindered_skeleton_eyes")
    if not ash_pile:
        r = IsoRenderer(size, size, yaw_deg=yaw_deg, pitch_deg=18.0, scale=8.2, center=(0, 16.5, 0))
        # Legs (2x12x2)
        draw_mc_entity_box(r, tex, (-3.0, 0, -1.0), (2, 12, 2), (0, 16))
        draw_mc_entity_box(r, tex, (1.0, 0, -1.0), (2, 12, 2), (0, 16))
        # Torso (8x12x4)
        draw_mc_entity_box(r, tex, (-4.0, 12, -2.0), (8, 12, 4), (16, 16))
        # Arms raised forward in aiming pose
        draw_mc_entity_box(r, tex, (-6.0, 12, -1.0), (2, 12, 2), (40, 16),
                           rotation={"origin": [-5.0, 22.0, 0.0], "axis": "x", "angle": -75})
        draw_mc_entity_box(r, tex, (4.0, 12, -1.0), (2, 12, 2), (40, 16),
                           rotation={"origin": [5.0, 22.0, 0.0], "axis": "x", "angle": -65})
        # Head (8x8x8)
        draw_mc_entity_box(r, tex, (-4.0, 24, -4.0), (8, 8, 8), (0, 0))
        # Emissive EyesLayer overlay (unshaded full-bright cyan eyes & ribcage soul core!)
        draw_mc_entity_box(r, eyes_tex, (-4.08, 11.92, -2.08), (8.16, 12.16, 4.16), (16, 16), shade=False)
        draw_mc_entity_box(r, eyes_tex, (-4.08, 23.92, -4.08), (8.16, 8.16, 8.16), (0, 0), shade=False)
    else:
        # Collapsed ASH_PILE mound (flat bones + glowing cyan embers!)
        r = IsoRenderer(size, size, yaw_deg=yaw_deg, pitch_deg=32.0, scale=9.0, center=(0, 3.5, 0))
        # Scattered flat skeleton parts on ground
        draw_mc_entity_box(r, tex, (-4.0, 0.5, -2.0), (8, 3.0, 10), (16, 16),
                           rotation={"origin": [0, 2, 3], "axis": "y", "angle": 18})
        draw_mc_entity_box(r, tex, (-4.5, 1.5, -9.5), (8, 7.0, 8), (0, 0),
                           rotation={"origin": [0, 4, -5], "axis": "z", "angle": 22})
        draw_mc_entity_box(r, tex, (4.0, 0.4, -4.0), (2, 2.0, 11), (40, 16),
                           rotation={"origin": [5, 1, 1], "axis": "y", "angle": -28})
        draw_mc_entity_box(r, tex, (-7.0, 0.4, -2.0), (2, 2.0, 11), (0, 16),
                           rotation={"origin": [-6, 1, 3], "axis": "y", "angle": 35})
        # Faint soul fire wisps hovering over ash pile
        fire_tex = TEX.get("minecraft:block/soul_fire_0")
        for fx, fz in ((-2, -2), (3, 1), (-1, 4)):
            verts = np.array([[fx - 2.5, 9, fz], [fx - 2.5, 2, fz], [fx + 2.5, 2, fz], [fx + 2.5, 9, fz]], dtype=np.float32)
            r.draw_quad(verts, np.array([[0, 0], [0, 16], [16, 16], [16, 0]], dtype=np.float32), fire_tex, shade=False, double_sided=True, alpha_blend=True)
    return r.to_rgba()


def build_sheet_3_entities():
    cv = Canvas(1800, 980)
    cv.draw_header(
        "Soulfire (魂焰) · 资产参考图 03 — 3D 生物模型状态机与投射物家族",
        "依据原版 BlazeModel / SkeletonModel 精确几何与 UV 渲染 · 含灵魂烈焰人护盾态/破盾态、不灭枯骨战斗态/余烬骨堆态"
    )

    entity_cards = [
        ("灵魂烈焰人 · 护盾战斗态", "SM-4: SHIELDED_COMBAT (60% 非魂伤减免)", render_soul_blaze_3d(True, 360, 158),
         "• 环绕幽蓝-紫曜魂盾光环\n• 三连发可近战弹反灵魂火焰弹\n• 魂燃 / 弹反火球立即击碎护盾"),
        ("灵魂烈焰人 · 破盾虚弱态", "SM-4: SHIELD_BROKEN (160t 重生倒计时)", render_soul_blaze_3d(False, 360, 150),
         "• 护盾破碎后承受全额伤害\n• 半血以下牵引周围亡灵吸魂回血\n• 击败掉落核心材料：灵魂烈焰棒"),
        ("不灭枯骨 · 魂矢战斗态", "SM-5: ALIVE (手持灵魂火矢长弓)", render_cindered_skeleton_3d(False, 360, 158),
         "• 焦灰炭化骨骼 + 发光幽蓝眼眶与肋骨\n• 箭矢自带魂燃，免疫日光灼烧\n• 非魂燃击杀不会真正死亡"),
        ("不灭枯骨 · 余烬骨堆态", "SM-5: ASH_PILE (100t 复燃倒计时)", render_cindered_skeleton_3d(True, 360, 152),
         "• 坍塌成颤抖骨堆并免疫普通物理攻击\n• 5 秒内未净化将以 60% 血量复活\n• 用魂火/魂燃工具净化 → 高概率掉泣魂晶"),
    ]

    cw, ch = 414, 520
    for i, (title, state, img, notes) in enumerate(entity_cards):
        x = 44 + i * (cw + 18)
        y = 122
        cv.rounded_rect(x, y, cw, ch, 14, fill_rgba=(0.105, 0.098, 0.165, 0.94), stroke_rgba=(0.30, 0.80, 0.96, 0.45), lw=1.4)
        cv.rounded_rect(x + 14, y + 14, cw - 28, 344, 10, fill_rgba=(0.055, 0.054, 0.092, 0.96))
        cv.blit_rgba(img, x + (cw - 360) // 2, y + 6, scale=1.0, nearest=False)
        cv.draw_text(title, x + 16, y + 368, "WenQuanYi Zen Hei Bold 15", (0.94, 0.98, 1.0, 1.0), width=cw - 32, center=True)
        cv.draw_text(state, x + 16, y + 394, "DejaVu Sans Mono 9.5", (0.45, 0.90, 1.0, 0.95), width=cw - 32, center=True)
        cv.draw_text(notes, x + 22, y + 422, "WenQuanYi Zen Hei 11.5", (0.78, 0.82, 0.90, 0.96), width=cw - 44)

    # Bottom row: Soul Ember + 3 Throwable Entities
    cv.draw_text("辅助实体与投射物家族 (Soul Ember & Projectiles)", 44, 666, "WenQuanYi Zen Hei Bold 17", (0.76, 0.56, 1.0, 1.0))
    projs = [
        ("soulfire:entity/soul_ember", "余魂微粒 (Soul Ember)", "soulfire:soul_ember", "击杀魂燃怪物生成，自动飞向泣魂碑 / 泣曜火盆 / 招魂提灯"),
        ("soulfire:item/soul_fire_charge", "灵魂火焰弹 (Soul Fireball)", "soulfire:soul_fireball", "可近战弹反、不破坏方块；命中魂燃敌人直接引爆魂焰迸裂"),
        ("soulfire:item/soul_flare_rocket", "灵魂侦察弹 (Soul Flare)", "soulfire:soul_flare", "升空 30t 后爆裂为幽蓝光环，令下方 32 格敌对生物发光 12 秒"),
        ("soulfire:item/eye_of_soul", "引魂之眼 (Eye of Soul)", "soulfire:eye_of_soul", "下界寻泣魂塔 / 主世界寻废弃传送门 / 潜行消耗回响碎片寻尸"),
    ]
    pw, ph = 414, 224
    for i, (tkey, title, eid, desc) in enumerate(projs):
        x = 44 + i * (pw + 18)
        y = 702
        cv.rounded_rect(x, y, pw, ph, 12, fill_rgba=(0.105, 0.098, 0.165, 0.94), stroke_rgba=(0.58, 0.36, 0.90, 0.42), lw=1.3)
        cv.rounded_rect(x + 18, y + 46, 128, 128, 10, fill_rgba=(0.055, 0.055, 0.095, 0.96))
        cv.blit_rgba(TEX.get(tkey), x + 18, y + 46, scale=8.0, nearest=True)
        cv.draw_text(title, x + 162, y + 36, "WenQuanYi Zen Hei Bold 14", (0.94, 0.98, 1.0, 1.0), width=238)
        cv.draw_text(eid, x + 162, y + 64, "DejaVu Sans Mono 10", (0.45, 0.88, 1.0, 0.95), width=238)
        cv.draw_text(desc, x + 162, y + 92, "WenQuanYi Zen Hei 12", (0.78, 0.82, 0.90, 0.95), width=238)

    cv.save(OUT_DIR / "03_3d_entities_showcase.png")


# ---------------------------------------------------------------------------
# Sheet 4: True 3D Textured Voxel Render of crying_soul_tower.nbt (13x19x13)
# ---------------------------------------------------------------------------
class NBTReader:
    def __init__(self, data: bytes):
        self.data = data
        self.pos = 0
    def read(self, n):
        out = self.data[self.pos : self.pos + n]
        self.pos += n
        return out
    def u8(self): return struct.unpack(">B", self.read(1))[0]
    def i16(self): return struct.unpack(">h", self.read(2))[0]
    def u16(self): return struct.unpack(">H", self.read(2))[0]
    def i32(self): return struct.unpack(">i", self.read(4))[0]
    def i64(self): return struct.unpack(">q", self.read(8))[0]
    def f32(self): return struct.unpack(">f", self.read(4))[0]
    def f64(self): return struct.unpack(">d", self.read(8))[0]
    def string(self): return self.read(self.u16()).decode("utf-8")
    def read_payload(self, t):
        if t == 1: return struct.unpack(">b", self.read(1))[0]
        if t == 2: return self.i16()
        if t == 3: return self.i32()
        if t == 4: return self.i64()
        if t == 5: return self.f32()
        if t == 6: return self.f64()
        if t == 7: return list(self.read(self.i32()))
        if t == 8: return self.string()
        if t == 9:
            et = self.u8(); n = self.i32()
            return [self.read_payload(et) for _ in range(n)]
        if t == 10:
            d = {}
            while True:
                nt = self.u8()
                if nt == 0: return d
                nm = self.string()
                d[nm] = self.read_payload(nt)
        if t == 11: return [self.i32() for _ in range(self.i32())]
        if t == 12: return [self.i64() for _ in range(self.i32())]
        raise ValueError(t)
    def read_root(self):
        assert self.u8() == 10
        _ = self.string()
        return self.read_payload(10)


def make_solid_tex(rgba_tuple):
    a = np.zeros((16, 16, 4), dtype=np.uint8)
    a[:, :] = rgba_tuple
    return a


CHEST_TEX = None
def get_chest_tex():
    global CHEST_TEX
    if CHEST_TEX is None:
        a = np.zeros((16, 16, 4), dtype=np.uint8)
        a[:, :] = (164, 114, 46, 255)
        a[0:2, :] = (92, 62, 24, 255)
        a[14:16, :] = (92, 62, 24, 255)
        a[:, 0:2] = (92, 62, 24, 255)
        a[:, 14:16] = (92, 62, 24, 255)
        a[5:7, :] = (56, 38, 16, 255)
        a[4:9, 7:9] = (225, 206, 110, 255)
        CHEST_TEX = a
    return CHEST_TEX


def get_block_face_textures(name: str, props: dict):
    """Map every block in crying_soul_tower.nbt to real Minecraft + Soulfire textures & voxel geometry."""
    if name == "minecraft:air":
        return None
    if name == "minecraft:polished_blackstone_bricks":
        t = TEX.get("minecraft:block/polished_blackstone_bricks")
        return ("cube", (t, t, t), True)
    if name == "minecraft:cracked_polished_blackstone_bricks":
        t = TEX.get("minecraft:block/cracked_polished_blackstone_bricks")
        return ("cube", (t, t, t), True)
    if name == "minecraft:blackstone":
        return ("cube", (TEX.get("minecraft:block/blackstone_top"), TEX.get("minecraft:block/blackstone"), TEX.get("minecraft:block/blackstone_top")), True)
    if name == "minecraft:basalt":
        return ("cube", (TEX.get("minecraft:block/basalt_top"), TEX.get("minecraft:block/basalt_side"), TEX.get("minecraft:block/basalt_top")), True)
    if name == "minecraft:polished_basalt":
        return ("cube", (TEX.get("minecraft:block/polished_basalt_top"), TEX.get("minecraft:block/polished_basalt_side"), TEX.get("minecraft:block/polished_basalt_top")), True)
    if name == "minecraft:bone_block":
        axis = props.get("axis", "y")
        top = TEX.get("minecraft:block/bone_block_top")
        side = TEX.get("minecraft:block/bone_block_side")
        return ("cube", (top, side, top) if axis == "y" else (side, top, side), True)
    if name == "minecraft:crying_obsidian":
        t = TEX.get("minecraft:block/crying_obsidian")
        return ("cube", (t, t, t), False)
    if name == "minecraft:soul_sand":
        t = TEX.get("minecraft:block/soul_sand")
        return ("cube", (t, t, t), True)
    if name == "minecraft:soul_soil":
        t = TEX.get("minecraft:block/soul_soil")
        return ("cube", (t, t, t), True)
    if name == "minecraft:polished_blackstone_brick_slab":
        t = TEX.get("minecraft:block/polished_blackstone_bricks")
        return ("slab", (t, t, t), True)
    if name == "minecraft:polished_blackstone_brick_stairs":
        t = TEX.get("minecraft:block/polished_blackstone_bricks")
        return ("stairs", (t, t, t), True)
    if name in ("minecraft:polished_blackstone_brick_wall", "minecraft:blackstone_wall"):
        t = TEX.get("minecraft:block/polished_blackstone_bricks" if "brick" in name else "minecraft:block/blackstone")
        return ("wall", (t, t, t), True)
    if name == "minecraft:chain":
        t = TEX.get("minecraft:block/chain")
        return ("chain", (t, t, t), True)
    if name == "minecraft:soul_lantern":
        t = TEX.get("minecraft:block/soul_lantern")
        return ("lantern", (t, t, t), False)
    if name == "minecraft:soul_fire":
        t = TEX.get("minecraft:block/soul_fire_0")
        return ("fire", (t, t, t), False)
    if name == "minecraft:chest":
        t = get_chest_tex()
        return ("chest", (t, t, t), True)
    if name == "soulfire:soul_runed_obsidian":
        act = props.get("activated") == "true"
        t = TEX.get("soulfire:block/soul_runed_obsidian_activated" if act else "soulfire:block/soul_runed_obsidian")
        return ("cube", (t, t, t), False)
    if name == "soulfire:soul_brazier":
        return ("brazier", (
            TEX.get("soulfire:block/soul_brazier_top"),
            TEX.get("soulfire:block/soul_brazier_side"),
            TEX.get("minecraft:block/soul_fire_0"),
        ), False)
    if name == "soulfire:soul_anchor":
        return ("anchor", (
            TEX.get("soulfire:block/soul_anchor_top"),
            TEX.get("soulfire:block/soul_anchor_side"),
            TEX.get("soulfire:block/soul_anchor_charge"),
        ), False)
    if name == "soulfire:soul_rod":
        t = TEX.get("soulfire:block/soul_rod")
        return ("rod", (t, t, t), False)
    if name == "soulfire:soul_sensor_lantern":
        t = TEX.get("soulfire:block/soul_sensor_lantern_lit")
        return ("lantern", (t, t, t), False)
    t = TEX.get("minecraft:block/blackstone")
    return ("cube", (t, t, t), True)


def render_tower_view(blocks_map: dict, size_xyz, img_w=820, img_h=780, yaw_deg=142.0, pitch_deg=26.0, scale=28.0, cutaway_z_max=None):
    sx, sy, sz = size_xyz
    r = IsoRenderer(img_w, img_h, yaw_deg=yaw_deg, pitch_deg=pitch_deg, scale=scale, center=(sx * 0.5, sy * 0.44, sz * 0.5))

    # Build quick solid occupancy set for hidden-face culling!
    solid_set = set()
    for pos, (name, props) in blocks_map.items():
        if cutaway_z_max is not None and pos[2] < cutaway_z_max and pos[1] >= 3:
            continue
        spec = get_block_face_textures(name, props)
        if spec and spec[0] == "cube":
            solid_set.add(pos)

    for (x, y, z), (name, props) in blocks_map.items():
        if cutaway_z_max is not None and z < cutaway_z_max and y >= 3:
            continue
        spec = get_block_face_textures(name, props)
        if spec is None:
            continue
        kind, (t_top, t_side, t_extra), shade = spec

        if kind == "cube":
            fspecs = {}
            dirs = [
                ("up",    (0, 1, 0),  t_top),
                ("down",  (0, -1, 0), t_extra),
                ("north", (0, 0, -1), t_side),
                ("south", (0, 0, 1),  t_side),
                ("west",  (-1, 0, 0), t_side),
                ("east",  (1, 0, 0),  t_side),
            ]
            for fn, (dx, dy, dz), tx in dirs:
                if (x + dx, y + dy, z + dz) not in solid_set:
                    fspecs[fn] = (tx, (0, 0, 16, 16))
            if fspecs:
                r.draw_box([x, y, z], [x + 1, y + 1, z + 1], fspecs, shade=shade)
        elif kind == "slab":
            fspecs = {fn: (t_side, (0, 8, 16, 16)) for fn in ("north", "south", "east", "west")}
            fspecs["up"] = (t_top, (0, 0, 16, 16))
            r.draw_box([x, y, z], [x + 1, y + 0.5, z + 1], fspecs, shade=True)
        elif kind == "stairs":
            fspecs = {fn: (t_side, (0, 8, 16, 16)) for fn in ("north", "south", "east", "west", "up")}
            r.draw_box([x, y, z], [x + 1, y + 0.5, z + 1], fspecs, shade=True)
            r.draw_box([x, y + 0.5, z + 0.5], [x + 1, y + 1.0, z + 1], fspecs, shade=True)
        elif kind == "wall":
            fspecs = {fn: (t_side, (4, 0, 12, 16)) for fn in ("north", "south", "east", "west", "up")}
            r.draw_box([x + 0.25, y, z + 0.25], [x + 0.75, y + 1.0, z + 0.75], fspecs, shade=True)
        elif kind == "rod":
            fspecs = {fn: (t_top, (0, 2, 2, 14)) for fn in ("north", "south", "east", "west")}
            fspecs["up"] = (t_top, (2, 0, 4, 2))
            r.draw_box([x + 0.4375, y + 0.25, z + 0.4375], [x + 0.5625, y + 1.0, z + 0.5625], fspecs, shade=False)
            bfspecs = {fn: (t_top, (4, 6, 10, 8)) for fn in ("north", "south", "east", "west")}
            bfspecs["up"] = (t_top, (4, 0, 10, 6))
            r.draw_box([x + 0.3125, y, z + 0.3125], [x + 0.6875, y + 0.125, z + 0.6875], bfspecs, shade=True)
        elif kind == "lantern":
            fspecs = {fn: (t_top, (0, 0, 8, 8)) for fn in ("north", "south", "east", "west")}
            fspecs["up"] = (t_top, (0, 8, 8, 16))
            fspecs["down"] = (t_top, (0, 8, 8, 16))
            r.draw_box([x + 0.25, y + 0.05, z + 0.25], [x + 0.75, y + 0.55, z + 0.75], fspecs, shade=False)
        elif kind == "chain":
            fspecs = {fn: (t_top, (0, 0, 4, 16)) for fn in ("north", "south", "east", "west")}
            r.draw_box([x + 0.44, y, z + 0.44], [x + 0.56, y + 1.0, z + 0.56], fspecs, shade=True)
        elif kind == "chest":
            fspecs = {fn: (t_top, (0, 0, 16, 16)) for fn in ("north", "south", "east", "west", "up")}
            r.draw_box([x + 0.06, y, z + 0.06], [x + 0.94, y + 0.88, z + 0.94], fspecs, shade=True)
        elif kind == "anchor":
            fspecs = {fn: (t_side, (0, 0, 16, 16)) for fn in ("north", "south", "east", "west")}
            fspecs["up"] = (t_top, (0, 0, 16, 16))
            r.draw_box([x + 0.05, y, z + 0.05], [x + 0.95, y + 0.88, z + 0.95], fspecs, shade=True)
        elif kind == "brazier":
            fspecs = {fn: (t_side, (0, 0, 16, 16)) for fn in ("north", "south", "east", "west")}
            fspecs["up"] = (t_top, (0, 0, 16, 16))
            r.draw_box([x + 0.06, y, z + 0.06], [x + 0.94, y + 0.62, z + 0.94], fspecs, shade=True)
            # Crossed soul fire flame inside brazier!
            v1 = np.array([[x + 0.15, y + 1.35, z + 0.15], [x + 0.15, y + 0.55, z + 0.15],
                           [x + 0.85, y + 0.55, z + 0.85], [x + 0.85, y + 1.35, z + 0.85]], dtype=np.float32)
            v2 = np.array([[x + 0.85, y + 1.35, z + 0.15], [x + 0.85, y + 0.55, z + 0.15],
                           [x + 0.15, y + 0.55, z + 0.85], [x + 0.15, y + 1.35, z + 0.85]], dtype=np.float32)
            uvs = np.array([[0, 0], [0, 16], [16, 16], [16, 0]], dtype=np.float32)
            r.draw_quad(v1, uvs, t_extra, shade=False, double_sided=True)
            r.draw_quad(v2, uvs, t_extra, shade=False, double_sided=True)
        elif kind == "fire":
            v1 = np.array([[x + 0.1, y + 0.95, z + 0.1], [x + 0.1, y, z + 0.1],
                           [x + 0.9, y, z + 0.9], [x + 0.9, y + 0.95, z + 0.9]], dtype=np.float32)
            v2 = np.array([[x + 0.9, y + 0.95, z + 0.1], [x + 0.9, y, z + 0.1],
                           [x + 0.1, y, z + 0.9], [x + 0.1, y + 0.95, z + 0.9]], dtype=np.float32)
            uvs = np.array([[0, 0], [0, 16], [16, 16], [16, 0]], dtype=np.float32)
            r.draw_quad(v1, uvs, t_top, shade=False, double_sided=True)
            r.draw_quad(v2, uvs, t_top, shade=False, double_sided=True)

    return r.to_rgba()


def build_sheet_4_structure():
    nbt_path = DATA / "structure" / "crying_soul_tower.nbt"
    root = NBTReader(gzip.decompress(nbt_path.read_bytes())).read_root()
    size_xyz = root["size"]
    palette = root["palette"]
    blocks_map = {}
    for b in root["blocks"]:
        pos = tuple(b["pos"])
        st = palette[b["state"]]
        blocks_map[pos] = (st["Name"], st.get("Properties", {}))

    cv = Canvas(1800, 1120)
    cv.draw_header(
        "Soulfire (魂焰) · 资产参考图 04 — 灵魂沙峡谷结构：泣魂塔 (crying_soul_tower.nbt)",
        f"尺寸 {size_xyz[0]}×{size_xyz[1]}×{size_xyz[2]} · {len(blocks_map)} 个方块 · {len(palette)} 种调色板状态 · DataVersion {root['DataVersion']}（真实原版 + 模组贴图 3D 渲染）"
    )

    # Left Hero Card: Full Front-Right 3/4 View
    cv.rounded_rect(44, 122, 846, 820, 14, fill_rgba=(0.10, 0.095, 0.16, 0.94), stroke_rgba=(0.28, 0.80, 0.96, 0.45), lw=1.5)
    cv.rounded_rect(58, 136, 818, 724, 10, fill_rgba=(0.055, 0.052, 0.090, 0.96))
    hero_img = render_tower_view(blocks_map, size_xyz, img_w=810, img_h=720, yaw_deg=142.0, pitch_deg=24.0, scale=27.5)
    cv.blit_rgba(hero_img, 62, 138, scale=1.0, nearest=False)
    cv.draw_text("全景正面 3/4 透视（玄武岩残塔 · 巨骨肋拱 · 悬挂灵魂灯笼 · 参差断尖）", 58, 876, "WenQuanYi Zen Hei Bold 15", (0.94, 0.98, 1.0, 1.0), width=818, center=True)
    cv.draw_text("自然生成于 minecraft:soul_sand_valley · 结构内刷新灵魂烈焰人与不灭枯骨", 58, 904, "WenQuanYi Zen Hei 12", (0.58, 0.82, 0.96, 0.95), width=818, center=True)

    # Right Cutaway Card: Altar & Rear Shrine Close-up (front wall sliced away z < 4)
    cv.rounded_rect(910, 122, 846, 820, 14, fill_rgba=(0.10, 0.095, 0.16, 0.94), stroke_rgba=(0.60, 0.35, 0.92, 0.48), lw=1.5)
    cv.rounded_rect(924, 136, 818, 724, 10, fill_rgba=(0.055, 0.052, 0.090, 0.96))
    cut_img = render_tower_view(blocks_map, size_xyz, img_w=810, img_h=720, yaw_deg=156.0, pitch_deg=27.0, scale=30.0, cutaway_z_max=4)
    cv.blit_rgba(cut_img, 928, 138, scale=1.0, nearest=False)
    cv.draw_text("内部剖面视角（直击中央「紫泪淬火」祭坛 + 后殿泣魂碑残龛 + 战利品箱）", 924, 876, "WenQuanYi Zen Hei Bold 15", (0.94, 0.98, 1.0, 1.0), width=818, center=True)
    cv.draw_text("核心教学构景：(6,6,6) 悬空哭泣黑曜石 垂直悬于 (6,4,6) 点燃泣曜火盆上方 2 格，自然滴落紫泪结晶", 924, 904, "WenQuanYi Zen Hei 12", (0.84, 0.62, 1.0, 0.96), width=818, center=True)

    # Bottom Feature & Block Legend Strip
    ly = 964
    cv.rounded_rect(44, ly, 1712, 122, 12, fill_rgba=(0.10, 0.095, 0.16, 0.94), stroke_rgba=(0.35, 0.50, 0.72, 0.38), lw=1.2)
    legend = [
        ("soulfire:block/soul_brazier_side", "泣曜火盆 (6,4,6)", "点燃态 · 中央祭坛"),
        ("minecraft:block/crying_obsidian", "哭泣的黑曜石 (6,6,6)", "悬空 2 格 · 紫泪催化"),
        ("soulfire:block/soul_anchor_side", "泣魂碑 (5,4,9)", "未充能 0/4 · 后殿神龛"),
        ("soulfire:block/soul_sensor_lantern_lit", "窥魂灯 (4,4,9)", "红石探测 · 守望祭坛"),
        ("soulfire:block/soul_rod", "魂焰长烛 ×3", "幽蓝光柱装饰"),
        ("soulfire:block/soul_runed_obsidian_activated", "魂纹黑曜石 ×5", "祭坛基座发光纹路"),
        ("minecraft:block/bone_block_side", "巨型化石骨拱", "灵魂沙峡谷主题骨架"),
        ("minecraft:block/polished_blackstone_bricks", "裂纹黑石与玄武岩", "残破哥特瞭望塔体"),
    ]
    for idx, (tkey, nm, sub) in enumerate(legend):
        lx = 64 + idx * 212
        cv.rounded_rect(lx, ly + 22, 48, 48, 6, fill_rgba=(0.05, 0.05, 0.09, 0.95))
        cv.blit_rgba(TEX.get(tkey), lx, ly + 22, scale=3.0, nearest=True)
        cv.draw_text(nm, lx + 56, ly + 22, "WenQuanYi Zen Hei Bold 11.5", (0.94, 0.98, 1.0, 1.0), width=150)
        cv.draw_text(sub, lx + 56, ly + 46, "WenQuanYi Zen Hei 10", (0.68, 0.76, 0.88, 0.95), width=150)
    cv.draw_text("战利品箱 (7,4,9) → LootTable: soulfire:chests/crying_soul_tower（含灵魂烈焰棒/粉、泣魂晶、引魂之眼、灵魂火焰附加/火矢附魔书）",
                 64, ly + 88, "WenQuanYi Zen Hei 12", (0.45, 0.92, 1.0, 0.95))

    cv.save(OUT_DIR / "04_crying_soul_tower_structure.png")


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    build_sheet_1_textures()
    build_sheet_2_3d_blocks()
    build_sheet_3_entities()
    build_sheet_4_structure()
    print("ALL 4 Soulfire Visual Reference Sheets generated successfully!")


if __name__ == "__main__":
    main()
