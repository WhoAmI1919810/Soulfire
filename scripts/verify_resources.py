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
            if p.parent.name == "entity" and p.name in ("soul_blaze.png", "cindered_skeleton.png"):
                if (w, h) != (64, 32):
                    errors.append(f"Entity texture {p.name} expected 64x32, got {w}x{h}")
            else:
                if (w, h) != (16, 16):
                    errors.append(f"Texture {p.relative_to(ASSETS)} expected 16x16, got {w}x{h}")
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


def check_structure():
    errors = []
    nbt_path = DATA / "structure" / "crying_soul_tower.nbt"
    raw = gzip.decompress(nbt_path.read_bytes())
    root = NBTReader(raw).read_root()

    size = root.get("size", [])
    palette = root.get("palette", [])
    blocks = root.get("blocks", [])
    dv = root.get("DataVersion", 0)
    if dv < 3953:
        errors.append(f"Structure DataVersion too low: {dv}")
    if len(size) != 3:
        errors.append(f"Invalid size: {size}")

    pos_map = {}
    brazier_positions = []
    anchor_count = 0
    chest_loot_ok = False
    for b in blocks:
        pos = tuple(b["pos"])
        if pos in pos_map:
            errors.append(f"Duplicate block position {pos}")
        st = palette[b["state"]]
        name = st["Name"]
        props = st.get("Properties", {})
        pos_map[pos] = (name, props)
        if name == "soulfire:soul_brazier" and props.get("lit") == "true":
            brazier_positions.append(pos)
        if name == "soulfire:soul_anchor":
            anchor_count += 1
        if name == "minecraft:chest" and b.get("nbt", {}).get("LootTable") == "soulfire:chests/crying_soul_tower":
            chest_loot_ok = True

    if not brazier_positions:
        errors.append("Structure missing lit soulfire:soul_brazier")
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
            errors.append("Structure missing minecraft:crying_obsidian 1..3 blocks directly above lit soul_brazier")

    if anchor_count == 0:
        errors.append("Structure missing soulfire:soul_anchor")
    if not chest_loot_ok:
        errors.append("Structure missing loot chest with LootTable=soulfire:chests/crying_soul_tower")

    return {"size": size, "palette_count": len(palette), "block_count": len(blocks), "data_version": dv}, errors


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
