#!/usr/bin/env python3
"""
Validate all Soulfire 1.21.1 JSON files, textures, 3D block models, and crying_soul_tower.nbt.
Also builds a magnified contact sheet PNG for visual QA inspection.
"""
import gzip
import json
import struct
import sys
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src" / "main" / "resources"
ASSETS = RES / "assets" / "soulfire"
DATA = RES / "data" / "soulfire"

VALID_ANGLES = {-45, -45.0, -22.5, 0, 0.0, 22.5, 45, 45.0}


def read_png_info(path: Path):
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", f"Not a PNG: {path}"
    length, tag = struct.unpack(">I4s", data[8:16])
    assert tag == b"IHDR" and length == 13, f"Invalid IHDR: {path}"
    w, h, bit_depth, color_type = struct.unpack(">IIBB", data[16:26])
    return w, h, bit_depth, color_type


def check_jsons():
    errors = []
    json_files = sorted(RES.rglob("*.json"))
    for jf in json_files:
        try:
            obj = json.loads(jf.read_text(encoding="utf-8"))
        except Exception as e:
            errors.append(f"Invalid JSON {jf}: {e}")
            continue

        # Block model validation
        if jf.parent == ASSETS / "models" / "block":
            textures = obj.get("textures", {})
            for tkey, tval in textures.items():
                if tval.startswith("#"):
                    continue
                if tval.startswith("soulfire:"):
                    rel = tval.split(":", 1)[1]
                    tpath = ASSETS / "textures" / f"{rel}.png"
                    if not tpath.exists():
                        errors.append(f"Missing texture {tval} referenced by {jf.name}")
            for idx, elem in enumerate(obj.get("elements", [])):
                for key in ("from", "to"):
                    vals = elem.get(key, [])
                    if len(vals) != 3 or any(v < -16 or v > 32 for v in vals):
                        errors.append(f"{jf.name} elem[{idx}].{key} out of [-16,32]: {vals}")
                if "rotation" in elem:
                    ang = elem["rotation"].get("angle", 0)
                    if ang not in VALID_ANGLES:
                        errors.append(f"{jf.name} elem[{idx}] illegal rotation angle {ang}")
                for face_name, face in elem.get("faces", {}).items():
                    tex = face.get("texture", "")
                    if tex.startswith("#") and tex[1:] not in textures:
                        errors.append(f"{jf.name} elem[{idx}].faces.{face_name} unresolved texture {tex}")
                    # Verify 1:1 UV pixel density (no Mixels!)
                    uv = face.get("uv")
                    if uv is not None:
                        f_c, t_c = elem["from"], elem["to"]
                        dx, dy, dz = abs(t_c[0] - f_c[0]), abs(t_c[1] - f_c[1]), abs(t_c[2] - f_c[2])
                        dims = {
                            "north": (dx, dy), "south": (dx, dy),
                            "east": (dz, dy), "west": (dz, dy),
                            "up": (dx, dz), "down": (dx, dz),
                        }
                        pw, ph = dims[face_name]
                        uw, uh = abs(uv[2] - uv[0]), abs(uv[3] - uv[1])
                        rot = face.get("rotation", 0)
                        if rot in (90, 270):
                            uw, uh = uh, uw
                        ru = (uw / pw) if pw > 1e-6 else 999.0
                        rv = (uh / ph) if ph > 1e-6 else 999.0
                        ratio = max(ru, 1.0 / ru if ru > 1e-6 else 999.0, rv, 1.0 / rv if rv > 1e-6 else 999.0)
                        if ratio > 1.05:
                            errors.append(f"{jf.name} elem[{idx}].faces.{face_name} UV mixel ratio {ratio:.2f}x")

        # Blockstate model ref validation
        if jf.parent == ASSETS / "blockstates":
            def check_apply(ap):
                if isinstance(ap, list):
                    for a in ap:
                        check_apply(a)
                elif isinstance(ap, dict) and "model" in ap:
                    m = ap["model"]
                    if m.startswith("soulfire:"):
                        mpath = ASSETS / "models" / f"{m.split(':', 1)[1]}.json"
                        if not mpath.exists():
                            errors.append(f"Missing block model {m} referenced by {jf.name}")
            for v in obj.get("variants", {}).values():
                check_apply(v)
            for part in obj.get("multipart", []):
                check_apply(part.get("apply"))

    return len(json_files), errors


def check_textures():
    errors = []
    pngs = sorted((ASSETS / "textures").rglob("*.png"))
    for p in pngs:
        try:
            w, h, bd, ct = read_png_info(p)
            if p.parent.name == "entity" and p.name in ("soul_blaze.png", "cindered_skeleton.png", "cindered_skeleton_eyes.png"):
                if (w, h) != (64, 32):
                    errors.append(f"Entity texture {p.name} expected 64x32, got {w}x{h}")
            elif p.parent.name == "entity" and p.name == "soul_sovereign.png":
                if (w, h) != (512, 512):
                    errors.append(f"Boss texture {p.name} expected 512x512, got {w}x{h}")
            elif p.parent.name == "entity" and p.name in ("dark_soul_core.png", "dark_soul_core_glow.png"):
                if (w, h) != (32, 32):
                    errors.append(f"Summon texture {p.name} expected 32x32, got {w}x{h}")
            elif p.parent.name == "entity" and p.name in ("sovereign_lantern.png", "sovereign_lantern_glow.png"):
                if (w, h) != (64, 64):
                    errors.append(f"Summon texture {p.name} expected 64x64, got {w}x{h}")
            elif p.parent.name == "mob_effect":
                if (w, h) != (18, 18):
                    errors.append(f"Mob effect icon {p.name} expected 18x18, got {w}x{h}")
            elif p.parent.name == "armor" and p.parent.parent.name == "models" and p.parent.parent.parent.name == "trims":
                if (w, h) != (64, 32):
                    errors.append(f"Armor trim texture {p.name} expected 64x32, got {w}x{h}")
            elif p.parent.name == "color_palettes" and p.parent.parent.name == "trims":
                if (w, h) != (8, 1):
                    errors.append(f"Trim color palette {p.name} expected 8x1, got {w}x{h}")
            else:
                mcmeta = Path(str(p) + ".mcmeta")
                if w == 16 and h > 16 and h % 16 == 0 and mcmeta.exists():
                    # Validate .mcmeta JSON
                    json.loads(mcmeta.read_text(encoding="utf-8"))
                elif (w, h) != (16, 16):
                    errors.append(f"Texture {p.relative_to(ASSETS)} expected 16x16 (or 16x16N with .mcmeta), got {w}x{h}")
        except Exception as e:
            errors.append(f"Corrupt PNG {p}: {e}")
    return len(pngs), errors


# Minimal NBT reader
class NBTReader:
    def __init__(self, data: bytes):
        self.data = data
        self.pos = 0

    def read(self, n):
        out = self.data[self.pos:self.pos + n]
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

    def read_payload(self, tag_type):
        if tag_type == 1: return struct.unpack(">b", self.read(1))[0]
        if tag_type == 2: return self.i16()
        if tag_type == 3: return self.i32()
        if tag_type == 4: return self.i64()
        if tag_type == 5: return self.f32()
        if tag_type == 6: return self.f64()
        if tag_type == 7:
            n = self.i32()
            return list(self.read(n))
        if tag_type == 8: return self.string()
        if tag_type == 9:
            elem_type = self.u8()
            n = self.i32()
            return [self.read_payload(elem_type) for _ in range(n)]
        if tag_type == 10:
            d = {}
            while True:
                t = self.u8()
                if t == 0:
                    return d
                name = self.string()
                d[name] = self.read_payload(t)
        if tag_type == 11:
            n = self.i32()
            return [self.i32() for _ in range(n)]
        if tag_type == 12:
            n = self.i32()
            return [self.i64() for _ in range(n)]
        raise ValueError(f"Unknown NBT tag {tag_type}")

    def read_root(self):
        t = self.u8()
        assert t == 10, f"Root must be compound, got {t}"
        _ = self.string()
        return self.read_payload(10)


def check_structure_file(filename, expected_loot_table, min_chests=1, min_entities=1):
    errors = []
    nbt_path = DATA / "structure" / filename
    raw = gzip.decompress(nbt_path.read_bytes())
    root = NBTReader(raw).read_root()

    size = root.get("size", [])
    palette = root.get("palette", [])
    blocks = root.get("blocks", [])
    entities = root.get("entities", [])
    dv = root.get("DataVersion", 0)
    if dv < 3953:
        errors.append(f"{filename}: Structure DataVersion too low: {dv}")
    if len(size) != 3:
        errors.append(f"{filename}: Invalid size: {size}")

    pos_map = {}
    brazier_positions = []
    anchor_count = 0
    chest_count = 0
    for b in blocks:
        pos = tuple(b["pos"])
        if pos in pos_map:
            errors.append(f"{filename}: Duplicate block position {pos}")
        st = palette[b["state"]]
        name = st["Name"]
        props = st.get("Properties", {})
        pos_map[pos] = (name, props)
        if name == "soulfire:soul_brazier" and props.get("lit") == "true":
            brazier_positions.append(pos)
        if name == "soulfire:soul_anchor":
            anchor_count += 1
        if name == "minecraft:chest" and b.get("nbt", {}).get("LootTable") == expected_loot_table:
            chest_count += 1

    if not brazier_positions:
        errors.append(f"{filename}: Structure missing lit soulfire:soul_brazier")
    else:
        catalysis_ok = False
        for bx, by, bz in brazier_positions:
            for dy in (1, 2, 3):
                above = pos_map.get((bx, by + dy, bz))
                if above is None or above[0] == "minecraft:air":
                    continue
                if above[0] == "minecraft:crying_obsidian":
                    catalysis_ok = True
                break
        if not catalysis_ok:
            errors.append(f"{filename}: Structure missing minecraft:crying_obsidian 1..3 blocks directly above lit soul_brazier")

    if anchor_count > 0:
        errors.append(f"{filename}: Structure should NOT contain free endgame soulfire:soul_anchor")
    if chest_count < min_chests:
        errors.append(f"{filename}: Expected >= {min_chests} loot chests ({expected_loot_table}), found {chest_count}")
    if len(entities) < min_entities:
        errors.append(f"{filename}: Expected >= {min_entities} embedded guardians, found {len(entities)}")

    return {
        "file": filename,
        "size": size,
        "palette_count": len(palette),
        "block_count": len(blocks),
        "chests": chest_count,
        "entities": len(entities),
        "data_version": dv,
    }, errors


def check_arena_file(filename):
    errors = []
    nbt_path = DATA / "structure" / filename
    raw = gzip.decompress(nbt_path.read_bytes())
    root = NBTReader(raw).read_root()
    size = root.get("size", [])
    palette = root.get("palette", [])
    blocks = root.get("blocks", [])
    dv = root.get("DataVersion", 0)
    if dv < 3953:
        errors.append(f"{filename}: Structure DataVersion too low: {dv}")
    altars = 0
    tnts = 0
    soul_fires = 0
    seen = set()
    for b in blocks:
        pos = tuple(b["pos"])
        if pos in seen:
            errors.append(f"{filename}: Duplicate block position {pos}")
        seen.add(pos)
        nm = palette[b["state"]]["Name"]
        if nm == "soulfire:crying_soul_altar":
            altars += 1
        elif nm == "minecraft:tnt":
            tnts += 1
        elif nm == "minecraft:soul_fire":
            soul_fires += 1
    if altars != 1:
        errors.append(f"{filename}: Expected exactly 1 soulfire:crying_soul_altar, found {altars}")
    if tnts < 4:
        errors.append(f"{filename}: Expected >= 4 tactical minecraft:tnt, found {tnts}")
    if soul_fires < 16:
        errors.append(f"{filename}: Expected >= 16 pillar soul_fire braziers, found {soul_fires}")
    return {
        "file": filename,
        "size": size,
        "palette_count": len(palette),
        "block_count": len(blocks),
        "altars": altars,
        "tnts": tnts,
        "data_version": dv,
    }, errors


def check_structure():
    infos = []
    errors = []
    for fname, loot, min_c, min_e in [
        ("crying_soul_tower.nbt", "soulfire:chests/crying_soul_tower", 1, 3),
        ("crying_soul_tower_grand.nbt", "soulfire:chests/crying_soul_tower_grand", 4, 6),
        ("crying_soul_tower_spawner.nbt", "soulfire:chests/crying_soul_tower_spawner_map", 1, 6),
    ]:
        info, err = check_structure_file(fname, loot, min_c, min_e)
        infos.append(info)
        errors.extend(err)
    ainfo, aerr = check_arena_file("soul_sovereign_arena.nbt")
    infos.append(ainfo)
    errors.extend(aerr)
    return infos, errors


def main():
    nj, jerr = check_jsons()
    nt, terr = check_textures()
    sinfo, serr = check_structure()
    print(f"JSON files checked: {nj} (errors: {len(jerr)})")
    print(f"PNG textures checked: {nt} (errors: {len(terr)})")
    print(f"Structure NBT: {sinfo} (errors: {len(serr)})")
    all_err = jerr + terr + serr
    for e in all_err:
        print("ERROR:", e)
    sys.exit(1 if all_err else 0)


if __name__ == "__main__":
    main()
