#!/usr/bin/env python3
"""
Architecturally integrate all 10 new Soulfire building blocks into the 4 mod structures:
  - crying_soul_tower.nbt         (13x19x13)
  - crying_soul_tower_grand.nbt   (21x27x21)
  - crying_soul_tower_spawner.nbt (21x27x21)
  - soul_sovereign_arena.nbt      (39x23x39)

Uses a 100% type-preserving NBT reader/writer so all entity NBT, chest LootTables,
spawner NBT, DataVersion, and vanilla numeric tag types round-trip faithfully.
"""

from __future__ import annotations

import collections
import gzip
import math
import pathlib
import shutil
import struct
from typing import Any

ROOT = pathlib.Path(__file__).resolve().parent.parent
STRUCT_DIR = ROOT / "src" / "main" / "resources" / "data" / "soulfire" / "structure"
BACKUP_DIR = pathlib.Path("/tmp/soulfire_structures_before")

# ---- Type-preserving NBT Reader & Writer ----
TAG_END = 0
TAG_BYTE = 1
TAG_SHORT = 2
TAG_INT = 3
TAG_LONG = 4
TAG_FLOAT = 5
TAG_DOUBLE = 6
TAG_BYTE_ARRAY = 7
TAG_STRING = 8
TAG_LIST = 9
TAG_COMPOUND = 10
TAG_INT_ARRAY = 11
TAG_LONG_ARRAY = 12


class TypedNBTReader:
    def __init__(self, data: bytes):
        self.data = data
        self.off = 0

    def _read(self, n: int) -> bytes:
        out = self.data[self.off : self.off + n]
        self.off += n
        return out

    def _u8(self) -> int:
        return struct.unpack(">B", self._read(1))[0]

    def _i8(self) -> int:
        return struct.unpack(">b", self._read(1))[0]

    def _i16(self) -> int:
        return struct.unpack(">h", self._read(2))[0]

    def _u16(self) -> int:
        return struct.unpack(">H", self._read(2))[0]

    def _i32(self) -> int:
        return struct.unpack(">i", self._read(4))[0]

    def _i64(self) -> int:
        return struct.unpack(">q", self._read(8))[0]

    def _f32(self) -> float:
        return struct.unpack(">f", self._read(4))[0]

    def _f64(self) -> float:
        return struct.unpack(">d", self._read(8))[0]

    def _str(self) -> str:
        n = self._u16()
        return self._read(n).decode("utf-8")

    def read_payload(self, t: int) -> Any:
        if t == TAG_BYTE:
            return self._i8()
        if t == TAG_SHORT:
            return self._i16()
        if t == TAG_INT:
            return self._i32()
        if t == TAG_LONG:
            return self._i64()
        if t == TAG_FLOAT:
            return self._f32()
        if t == TAG_DOUBLE:
            return self._f64()
        if t == TAG_BYTE_ARRAY:
            n = self._i32()
            return self._read(n)
        if t == TAG_STRING:
            return self._str()
        if t == TAG_LIST:
            elem_t = self._u8()
            n = self._i32()
            return (elem_t, [self.read_payload(elem_t) for _ in range(n)])
        if t == TAG_COMPOUND:
            items: dict[str, tuple[int, Any]] = {}
            while True:
                ft = self._u8()
                if ft == TAG_END:
                    return items
                name = self._str()
                items[name] = (ft, self.read_payload(ft))
        if t == TAG_INT_ARRAY:
            n = self._i32()
            return [self._i32() for _ in range(n)]
        if t == TAG_LONG_ARRAY:
            n = self._i32()
            return [self._i64() for _ in range(n)]
        raise ValueError(f"Unknown NBT tag type {t}")

    def read_root(self) -> tuple[str, dict[str, tuple[int, Any]]]:
        t = self._u8()
        assert t == TAG_COMPOUND, f"Expected root compound, got {t}"
        name = self._str()
        return name, self.read_payload(TAG_COMPOUND)


class TypedNBTWriter:
    def __init__(self):
        self.buf = bytearray()

    def _str(self, s: str) -> None:
        raw = s.encode("utf-8")
        self.buf.extend(struct.pack(">H", len(raw)))
        self.buf.extend(raw)

    def write_payload(self, t: int, val: Any) -> None:
        if t == TAG_BYTE:
            self.buf.extend(struct.pack(">b", val))
        elif t == TAG_SHORT:
            self.buf.extend(struct.pack(">h", val))
        elif t == TAG_INT:
            self.buf.extend(struct.pack(">i", val))
        elif t == TAG_LONG:
            self.buf.extend(struct.pack(">q", val))
        elif t == TAG_FLOAT:
            self.buf.extend(struct.pack(">f", val))
        elif t == TAG_DOUBLE:
            self.buf.extend(struct.pack(">d", val))
        elif t == TAG_BYTE_ARRAY:
            self.buf.extend(struct.pack(">i", len(val)))
            self.buf.extend(val)
        elif t == TAG_STRING:
            self._str(val)
        elif t == TAG_LIST:
            elem_t, elems = val
            self.buf.extend(struct.pack(">Bi", elem_t, len(elems)))
            for e in elems:
                self.write_payload(elem_t, e)
        elif t == TAG_COMPOUND:
            for k, (ft, fv) in val.items():
                self.buf.extend(struct.pack(">B", ft))
                self._str(k)
                self.write_payload(ft, fv)
            self.buf.append(TAG_END)
        elif t == TAG_INT_ARRAY:
            self.buf.extend(struct.pack(">i", len(val)))
            for x in val:
                self.buf.extend(struct.pack(">i", x))
        elif t == TAG_LONG_ARRAY:
            self.buf.extend(struct.pack(">i", len(val)))
            for x in val:
                self.buf.extend(struct.pack(">q", x))
        else:
            raise ValueError(f"Unknown NBT tag type {t}")

    def write_root(self, name: str, root: dict[str, tuple[int, Any]]) -> bytes:
        self.buf.append(TAG_COMPOUND)
        self._str(name)
        self.write_payload(TAG_COMPOUND, root)
        return bytes(self.buf)


# ---- Structure Editing Abstraction ----
BlockState = tuple[str, tuple[tuple[str, str], ...]]


def make_state(name: str, props: dict[str, str] | None = None) -> BlockState:
    if not props:
        return (name, ())
    return (name, tuple(sorted(props.items())))


def state_name(st: BlockState) -> str:
    return st[0]


def state_props(st: BlockState) -> dict[str, str]:
    return dict(st[1])


NON_SOLID_FOR_CONNECT = {
    "minecraft:air",
    "minecraft:soul_fire",
    "minecraft:soul_lantern",
    "minecraft:chain",
    "soulfire:soul_rod",
    "soulfire:soul_sensor_lantern",
    "soulfire:soul_brazier",
    "soulfire:crying_soul_altar",
    "minecraft:chest",
    "minecraft:spawner",
}

WALL_BLOCKS = {
    "soulfire:soul_brick_wall",
    "minecraft:polished_blackstone_brick_wall",
    "minecraft:blackstone_wall",
}

PANE_BLOCKS = {
    "soulfire:soul_glass_pane",
}

STAIR_OR_SLAB = {
    "soulfire:soul_brick_stairs",
    "soulfire:soul_brick_slab",
    "minecraft:polished_blackstone_brick_stairs",
    "minecraft:polished_blackstone_brick_slab",
}


class StructureDoc:
    def __init__(self, path: pathlib.Path):
        raw = gzip.decompress(path.read_bytes())
        self.root_name, self.root = TypedNBTReader(raw).read_root()
        _, size_list = self.root["size"][1]
        self.size = tuple(size_list)
        _, pal_list = self.root["palette"][1]
        palette: list[BlockState] = []
        for entry in pal_list:
            nm = entry["Name"][1]
            props = {}
            if "Properties" in entry:
                for pk, (_, pv) in entry["Properties"][1].items():
                    props[pk] = pv
            palette.append(make_state(nm, props))

        self.grid: dict[tuple[int, int, int], BlockState] = {}
        self.block_nbt: dict[tuple[int, int, int], tuple[int, Any]] = {}
        _, blk_list = self.root["blocks"][1]
        for b in blk_list:
            pos = tuple(b["pos"][1][1])
            st = palette[b["state"][1]]
            self.grid[pos] = st
            if "nbt" in b:
                self.block_nbt[pos] = b["nbt"]

    def get(self, x: int, y: int, z: int) -> BlockState:
        return self.grid.get((x, y, z), make_state("minecraft:air"))

    def name(self, x: int, y: int, z: int) -> str:
        return self.get(x, y, z)[0]

    def set(self, x: int, y: int, z: int, name: str, props: dict[str, str] | None = None) -> None:
        assert (x, y, z) not in self.block_nbt, f"Refusing to overwrite block entity at {(x,y,z)}"
        self.grid[(x, y, z)] = make_state(name, props)

    def _connects_wall(self, x: int, y: int, z: int) -> bool:
        nm = self.name(x, y, z)
        if nm in NON_SOLID_FOR_CONNECT or nm in STAIR_OR_SLAB:
            return False
        if nm in ("soulfire:soul_glass", "soulfire:soul_grate"):
            return False
        return True

    def _connects_pane(self, x: int, y: int, z: int) -> bool:
        nm = self.name(x, y, z)
        if nm in PANE_BLOCKS or nm == "soulfire:soul_glass":
            return True
        if nm in NON_SOLID_FOR_CONNECT or nm in WALL_BLOCKS or nm in STAIR_OR_SLAB:
            return False
        return True

    def _is_soul_heat_source(self, x: int, y: int, z: int) -> bool:
        st = self.get(x, y, z)
        nm = st[0]
        props = dict(st[1])
        if nm in (
            "minecraft:soul_fire",
            "minecraft:soul_lantern",
            "minecraft:soul_torch",
            "minecraft:soul_wall_torch",
            "soulfire:soulfire_lamp",
        ):
            return True
        if nm in ("minecraft:soul_campfire", "soulfire:soul_brazier"):
            return props.get("lit", "true") == "true"
        return False

    def recompute_connections(self) -> None:
        """Compute accurate Minecraft 1.21.1 wall, glass pane, and 6-way connected soul grate properties."""
        updates: dict[tuple[int, int, int], BlockState] = {}
        grate_positions: list[tuple[int, int, int]] = []
        grate_waterlogged: dict[tuple[int, int, int], bool] = {}

        for (x, y, z), st in self.grid.items():
            nm = st[0]
            if nm in WALL_BLOCKS:
                above_nm = self.name(x, y + 1, z)
                above_solid = above_nm not in NON_SOLID_FOR_CONNECT and above_nm not in STAIR_OR_SLAB
                dirs = {
                    "north": self._connects_wall(x, y, z - 1),
                    "south": self._connects_wall(x, y, z + 1),
                    "west": self._connects_wall(x - 1, y, z),
                    "east": self._connects_wall(x + 1, y, z),
                }
                side_vals = {
                    d: (("tall" if above_solid else "low") if conn else "none")
                    for d, conn in dirs.items()
                }
                straight_ns = dirs["north"] and dirs["south"] and not dirs["east"] and not dirs["west"]
                straight_ew = dirs["east"] and dirs["west"] and not dirs["north"] and not dirs["south"]
                up = "false" if ((straight_ns or straight_ew) and not above_solid) else "true"
                side_vals["up"] = up
                side_vals["waterlogged"] = "false"
                updates[(x, y, z)] = make_state(nm, side_vals)
            elif nm in PANE_BLOCKS:
                props = {
                    "north": "true" if self._connects_pane(x, y, z - 1) else "false",
                    "south": "true" if self._connects_pane(x, y, z + 1) else "false",
                    "west": "true" if self._connects_pane(x - 1, y, z) else "false",
                    "east": "true" if self._connects_pane(x + 1, y, z) else "false",
                    "waterlogged": "false",
                }
                updates[(x, y, z)] = make_state(nm, props)
            elif nm == "soulfire:soul_grate":
                grate_positions.append((x, y, z))
                grate_waterlogged[(x, y, z)] = dict(st[1]).get("waterlogged", "false") == "true"

        if grate_positions:
            grate_set = set(grate_positions)
            heat: dict[tuple[int, int, int], int] = {}
            for pos in grate_positions:
                if grate_waterlogged[pos]:
                    heat[pos] = 0
                elif self._is_soul_heat_source(pos[0], pos[1] - 1, pos[2]):
                    heat[pos] = 3
                else:
                    heat[pos] = 0
            # Monotonic heat propagation across 6-adjacent non-waterlogged grates (3 passes = exact fixed point)
            for _ in range(3):
                next_heat = dict(heat)
                for x, y, z in grate_positions:
                    if grate_waterlogged[(x, y, z)] or heat[(x, y, z)] == 3:
                        continue
                    best = heat[(x, y, z)]
                    for dx, dy, dz in ((0,0,-1), (1,0,0), (0,0,1), (-1,0,0), (0,1,0), (0,-1,0)):
                        nb = (x + dx, y + dy, z + dz)
                        if nb in grate_set and not grate_waterlogged[nb]:
                            best = max(best, heat[nb] - 1)
                    next_heat[(x, y, z)] = best
                heat = next_heat
            for x, y, z in grate_positions:
                props = {
                    "north": "true" if (x, y, z - 1) in grate_set else "false",
                    "east": "true" if (x + 1, y, z) in grate_set else "false",
                    "south": "true" if (x, y, z + 1) in grate_set else "false",
                    "west": "true" if (x - 1, y, z) in grate_set else "false",
                    "up": "true" if (x, y + 1, z) in grate_set else "false",
                    "down": "true" if (x, y - 1, z) in grate_set else "false",
                    "waterlogged": "true" if grate_waterlogged[(x, y, z)] else "false",
                    "heat": str(heat[(x, y, z)]),
                }
                updates[(x, y, z)] = make_state("soulfire:soul_grate", props)

        self.grid.update(updates)

    def save(self, path: pathlib.Path) -> None:
        self.recompute_connections()
        pal_index: dict[BlockState, int] = {}
        pal_nbt: list[dict[str, tuple[int, Any]]] = []

        def get_idx(st: BlockState) -> int:
            if st not in pal_index:
                pal_index[st] = len(pal_nbt)
                entry: dict[str, tuple[int, Any]] = {"Name": (TAG_STRING, st[0])}
                if st[1]:
                    entry["Properties"] = (
                        TAG_COMPOUND,
                        {k: (TAG_STRING, v) for k, v in st[1]},
                    )
                pal_nbt.append(entry)
            return pal_index[st]

        blocks_nbt: list[dict[str, tuple[int, Any]]] = []
        for pos in sorted(self.grid.keys()):
            st = self.grid[pos]
            b: dict[str, tuple[int, Any]] = {
                "pos": (TAG_LIST, (TAG_INT, list(pos))),
                "state": (TAG_INT, get_idx(st)),
            }
            if pos in self.block_nbt:
                b["nbt"] = self.block_nbt[pos]
            blocks_nbt.append(b)

        self.root["palette"] = (TAG_LIST, (TAG_COMPOUND, pal_nbt))
        self.root["blocks"] = (TAG_LIST, (TAG_COMPOUND, blocks_nbt))
        writer = TypedNBTWriter()
        raw = writer.write_root(self.root_name, self.root)
        path.write_bytes(gzip.compress(raw))


# ---- Structure-Specific Architectural Upgrades ----
BLACKSTONE_MASONRY = {
    "minecraft:polished_blackstone_bricks",
    "minecraft:cracked_polished_blackstone_bricks",
    "minecraft:blackstone",
    "minecraft:polished_blackstone",
}


def upgrade_small_tower(doc: StructureDoc) -> None:
    """Upgrade crying_soul_tower.nbt (13x19x13)."""
    sx, sy, sz = doc.size

    # 1. Entrance stairs -> soul_brick_stairs
    for pos, st in list(doc.grid.items()):
        if state_name(st) == "minecraft:polished_blackstone_brick_stairs":
            doc.set(*pos, "soulfire:soul_brick_stairs", state_props(st))

    # 2. Corner basalt pillar shafts & towering back spires -> soul_veined_basalt
    pillar_cores = {(2, 2), (10, 2), (2, 10), (10, 10)}
    for y in range(2, sy):
        for (px, pz) in pillar_cores:
            if doc.name(px, y, pz) in ("minecraft:polished_basalt", "minecraft:basalt"):
                doc.set(px, y, pz, "soulfire:soul_veined_basalt", {"axis": "y"})
    # Also accent inner pillar trim on Y=3 and Y=5 at the 4 corners
    for x, z in [(2, 3), (3, 2), (9, 2), (10, 3), (2, 9), (3, 10), (9, 10), (10, 9)]:
        if doc.name(x, 3, z) == "minecraft:polished_basalt":
            doc.set(x, 3, z, "soulfire:soul_veined_basalt", {"axis": "y"})

    # 3. Sanctuary ceremonial floor inlay (Y=2) -> soul_bricks + chiseled_soul_bricks + soulfire_lamp
    for x in range(4, 9):
        for z in range(3, 9):
            if doc.name(x, 2, z) in BLACKSTONE_MASONRY:
                doc.set(x, 2, z, "soulfire:soul_bricks")
    for x, z in [(4, 4), (8, 4), (4, 8), (8, 8), (4, 7), (8, 7)]:
        # (4,2,7) & (8,2,7) directly support soul_fire at Y=3!
        doc.set(x, 2, z, "soulfire:chiseled_soul_bricks")
    # Recessed sanctuary approach lamps flush in floor corners
    for x, z in [(3, 3), (9, 3)]:
        if doc.name(x, 2, z) in BLACKSTONE_MASONRY:
            doc.set(x, 2, z, "soulfire:soulfire_lamp")

    # 4. Recessed Soul Grate fire trench right in front of the central brazier dais!
    for x in (5, 6, 7):
        doc.set(x, 0, 4, "soulfire:soul_bricks")
        doc.set(x, 1, 4, "minecraft:soul_fire")
        doc.set(x, 2, 4, "soulfire:soul_grate", {"waterlogged": "false"})

    # 5. Back shrine dais & wall accents (z=9..10)
    for x in range(4, 9):
        if doc.name(x, 3, 9) in BLACKSTONE_MASONRY:
            doc.set(x, 3, 9, "soulfire:chiseled_soul_bricks" if x in (4, 8) else "soulfire:soul_bricks")
    for x in (4, 8):
        if doc.name(x, 3, 10) in BLACKSTONE_MASONRY:
            doc.set(x, 3, 10, "soulfire:soulfire_lamp")
    for x in (5, 6, 7):
        if doc.name(x, 3, 10) in BLACKSTONE_MASONRY:
            doc.set(x, 3, 10, "soulfire:soul_bricks")
        if doc.name(x, 4, 10) in BLACKSTONE_MASONRY:
            doc.set(x, 4, 10, "soulfire:soul_bricks")
    # Back wall upper lintel band (Y=10, z=10)
    for x in range(5, 8):
        if doc.name(x, 10, 10) in BLACKSTONE_MASONRY:
            doc.set(x, 10, 10, "soulfire:chiseled_soul_bricks" if x == 6 else "soulfire:soul_bricks")

    # 6. Tall Gothic back lancet windows (z=10, Y=5..7) -> soul_glass_pane + upper clerestory soul_glass (Y=9)
    for x in (4, 5, 7, 8):
        for y in (5, 6, 7):
            if doc.name(x, y, 10) == "minecraft:air":
                doc.set(x, y, 10, "soulfire:soul_glass_pane", {
                    "north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"
                })
    for x in (5, 7):
        if doc.name(x, 9, 10) == "minecraft:air":
            doc.set(x, 9, 10, "soulfire:soul_glass")

    # 7. Parapet slabs & spire finials -> soul_brick_slab & soul_brick_wall
    for pos, st in list(doc.grid.items()):
        nm = state_name(st)
        if nm == "minecraft:polished_blackstone_brick_slab":
            doc.set(*pos, "soulfire:soul_brick_slab", state_props(st))
        elif nm in ("minecraft:polished_blackstone_brick_wall", "minecraft:blackstone_wall"):
            doc.set(*pos, "soulfire:soul_brick_wall", state_props(st))


def upgrade_grand_tower(doc: StructureDoc) -> None:
    """Upgrade crying_soul_tower_grand.nbt & crying_soul_tower_spawner.nbt (21x27x21)."""
    sx, sy, sz = doc.size

    # 1. All stairs -> soul_brick_stairs (exterior grand steps, interior climbing stairs, crypt stairs)
    for pos, st in list(doc.grid.items()):
        if state_name(st) == "minecraft:polished_blackstone_brick_stairs":
            doc.set(*pos, "soulfire:soul_brick_stairs", state_props(st))

    # 2. All parapet slabs & guardrails/battlement walls -> soul_brick_slab & soul_brick_wall
    for pos, st in list(doc.grid.items()):
        nm = state_name(st)
        if nm == "minecraft:polished_blackstone_brick_slab":
            doc.set(*pos, "soulfire:soul_brick_slab", state_props(st))
        elif nm in ("minecraft:polished_blackstone_brick_wall", "minecraft:blackstone_wall"):
            doc.set(*pos, "soulfire:soul_brick_wall", state_props(st))

    # 3. Rising corner basalt pillars (Y=5..17) & rooftop flame spire shafts (Y=21, 23) -> soul_veined_basalt
    for y in range(5, sy):
        for x in range(sx):
            for z in range(sz):
                if doc.name(x, y, z) == "minecraft:polished_basalt":
                    # Leave Y=4 and below as dark basalt plinth; veined basalt rises dramatically upward
                    doc.set(x, y, z, "soulfire:soul_veined_basalt", {"axis": "y"})

    # 4. Crypt / Vault (Y=0..2, x=6..14, z=12..16) — never touch spawner (10,1,13) or chest (10,1,15) or crying_obsidian (10,1,16)!
    for x in (7, 13):
        if doc.name(x, 1, 15) == "minecraft:soul_soil":
            doc.set(x, 1, 15, "soulfire:chiseled_soul_bricks")  # burns soul_fire at Y=2!
    for x in (7, 13):
        if doc.name(x, 2, 16) == "minecraft:air":
            doc.set(x, 2, 16, "soulfire:soulfire_lamp")
    # Crypt floor border inlay at Y=0
    for x in range(6, 15):
        for z in (12, 16):
            if doc.name(x, 0, z) in BLACKSTONE_MASONRY:
                doc.set(x, 0, z, "soulfire:soul_bricks")
    # Crypt-peek wrought-iron skylight grate in main floor at Y=4 (x=9..11, z=13..14) directly above open crypt ceiling (Y=3 is air!)
    for x in (9, 10, 11):
        for z in (13, 14):
            if doc.name(x, 3, z) == "minecraft:air" and (x, 4, z) not in doc.block_nbt:
                doc.set(x, 4, z, "soulfire:soul_grate", {"waterlogged": "false"})

    # 5. Ground Hall (Y=4..6): cardinal Soul Grate fire trenches, Soul Bricks boulevards, Chiseled fire pedestals & Soulfire Lamps
    # North trench (x=10, z=4..7), West trench (z=10, x=4..7), East trench (z=10, x=13..16)
    trench_cells = (
        [(10, z) for z in range(4, 8)]
        + [(x, 10) for x in range(4, 8)]
        + [(x, 10) for x in range(13, 17)]
    )
    for tx, tz in trench_cells:
        doc.set(tx, 2, tz, "soulfire:soul_bricks")
        doc.set(tx, 3, tz, "minecraft:soul_fire")
        doc.set(tx, 4, tz, "soulfire:soul_grate", {"waterlogged": "false"})

    # Flanking ceremonial Soul Bricks walkway strips on Y=4
    walkway_cells = (
        [(x, z) for x in (9, 11) for z in range(3, 8)]
        + [(x, z) for z in (9, 11) for x in range(3, 8)]
        + [(x, z) for z in (9, 11) for x in range(13, 18)]
        + [(x, z) for x in range(8, 13) for z in (15,)]
    )
    for wx, wz in walkway_cells:
        if doc.name(wx, 4, wz) in BLACKSTONE_MASONRY or doc.name(wx, 4, wz) == "minecraft:soul_soil":
            doc.set(wx, 4, wz, "soulfire:soul_bricks")

    # 4 corner fire pedestals under Y=5 soul_fire -> chiseled_soul_bricks
    for fx, fz in [(8, 8), (12, 8), (8, 12), (12, 12)]:
        doc.set(fx, 4, fz, "soulfire:chiseled_soul_bricks")

    # 4 recessed Soulfire Lamps framing the central brazier court
    for lx, lz in [(7, 7), (13, 7), (7, 13), (13, 13)]:
        if doc.name(lx, 4, lz) in BLACKSTONE_MASONRY or doc.name(lx, 4, lz) == "minecraft:soul_soil":
            doc.set(lx, 4, lz, "soulfire:soulfire_lamp")

    # Ground-floor south shrine dais (Y=5, z=16..17, x=8..12)
    for x in range(8, 13):
        for z in (16, 17):
            if doc.name(x, 5, z) in BLACKSTONE_MASONRY:
                doc.set(x, 5, z, "soulfire:chiseled_soul_bricks" if x in (8, 12) else "soulfire:soul_bricks")

    # 6. Tall Gothic Windows across ALL 4 walls -> soul_glass_pane + soul_glass apex keystone!
    # 6a. South Ground-Floor Altar Clerestory Window (z=18, x=9..11, Y=7..9) — above the solid shrine backing!
    for x in (9, 10, 11):
        for y in (7, 8, 9):
            if doc.name(x, y, 18) == "minecraft:air":
                doc.set(x, y, 18, "soulfire:soul_glass_pane", {
                    "north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"
                })
    # 6b. 2nd-Floor Arched Gothic Lancet Windows on all 4 facades (Y=13..15 panes, Y=16 apex soul_glass)
    for z_wall in (2, 18):
        for x in (9, 10, 11):
            for y in (13, 14, 15):
                if doc.name(x, y, z_wall) == "minecraft:air":
                    doc.set(x, y, z_wall, "soulfire:soul_glass_pane", {
                        "north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"
                    })
        if doc.name(10, 16, z_wall) == "minecraft:air":
            doc.set(10, 16, z_wall, "soulfire:soul_glass")
    for x_wall in (2, 18):
        for z in (9, 10, 11):
            for y in (13, 14, 15):
                if doc.name(x_wall, y, z) == "minecraft:air":
                    doc.set(x_wall, y, z, "soulfire:soul_glass_pane", {
                        "north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"
                    })
        if doc.name(x_wall, 16, 10) == "minecraft:air":
            doc.set(x_wall, 16, 10, "soulfire:soul_glass")

    # 7. Exterior cornice bands (Y=12 & Y=19) & Mid-Gallery / Rooftop Soul Bricks floor inlays
    for y_band in (12, 19):
        for i in range(5, 16):
            for pos in [(i, y_band, 2), (i, y_band, 18), (2, y_band, i), (18, y_band, i)]:
                if doc.name(*pos) in BLACKSTONE_MASONRY:
                    doc.set(*pos, "soulfire:chiseled_soul_bricks" if i in (5, 10, 15) else "soulfire:soul_bricks")

    # Mid-Gallery (Y=11) ring walkway around the atrium & 4 recessed gallery floor lamps
    for x in range(5, 16):
        for z in (5, 15):
            if doc.name(x, 11, z) in BLACKSTONE_MASONRY:
                doc.set(x, 11, z, "soulfire:soul_bricks")
    for z in range(6, 15):
        for x in (5, 15):
            if doc.name(x, 11, z) in BLACKSTONE_MASONRY:
                doc.set(x, 11, z, "soulfire:soul_bricks")
    for lx, lz in [(6, 6), (14, 6), (6, 14), (14, 14)]:
        if doc.name(lx, 11, lz) in BLACKSTONE_MASONRY:
            doc.set(lx, 11, lz, "soulfire:soulfire_lamp")

    # 8. Rooftop (Y=18..26): Soul Bricks perimeter walk, glowing corner floor vents (soul_grate over soulfire_lamp),
    # and chiseled_soul_bricks spire fire capitals at Y=25!
    for x in range(5, 16):
        for z in (5, 15):
            if doc.name(x, 18, z) in BLACKSTONE_MASONRY:
                doc.set(x, 18, z, "soulfire:soul_bricks")
    for z in range(6, 15):
        for x in (5, 15):
            if doc.name(x, 18, z) in BLACKSTONE_MASONRY:
                doc.set(x, 18, z, "soulfire:soul_bricks")
    for vx, vz in [(5, 5), (15, 5), (5, 15), (15, 15)]:
        doc.set(vx, 17, vz, "soulfire:soulfire_lamp")
        doc.set(vx, 18, vz, "soulfire:soul_grate", {"waterlogged": "false"})
    # 4 rooftop corner flame spires (Y=25 under soul_fire at Y=26) -> chiseled_soul_bricks
    for fx, fz in [(3, 3), (17, 3), (3, 17), (17, 17)]:
        if doc.name(fx, 25, fz) == "minecraft:soul_soil":
            doc.set(fx, 25, fz, "soulfire:chiseled_soul_bricks")


def upgrade_boss_arena(doc: StructureDoc) -> None:
    """Upgrade soul_sovereign_arena.nbt (39x23x39) while keeping Boss combat flat, fast, and exploit-free."""
    cx, cz = 19, 19
    tnt_spots = {(19, 6), (19, 32), (6, 19), (32, 19)}

    # 1. Central Altar Dais stairs -> soul_brick_stairs & inner dais cardinal faces -> chiseled_soul_bricks
    for pos, st in list(doc.grid.items()):
        if state_name(st) == "minecraft:polished_blackstone_brick_stairs":
            doc.set(*pos, "soulfire:soul_brick_stairs", state_props(st))
    for x, z in [(18, 19), (20, 19), (19, 18), (19, 20), (19, 19)]:
        if doc.name(x, 4, z) in (
            "minecraft:polished_blackstone_bricks",
            "minecraft:chiseled_polished_blackstone",
        ):
            doc.set(x, 4, z, "soulfire:chiseled_soul_bricks")

    # 2. Four Cardinal Ceremonial Avenues (Y=3):
    #    - Center stripe: glowing Soul Grate fire trench (soul_grate @ Y=3, soul_fire @ Y=2, soul_bricks @ Y=1)
    #      with safe solid chiseled_soul_bricks + soulfire_lamp buffer around every tactical TNT block!
    #    - Side stripes: Soul Bricks + Chiseled Soul Bricks Soul Speed highway!
    def near_tnt(x: int, z: int) -> bool:
        return any(abs(x - tx) <= 1 and abs(z - tz) <= 1 for tx, tz in tnt_spots)

    # North & South avenues (x=18..20, z=2..15 & z=23..36)
    for z in list(range(2, 16)) + list(range(23, 37)):
        for x in (18, 20):
            if doc.name(x, 3, z) != "minecraft:air":
                doc.set(x, 3, z, "soulfire:chiseled_soul_bricks" if z % 4 == 0 else "soulfire:soul_bricks")
        # Center line x=19
        if (19, z) in tnt_spots:
            doc.set(19, 3, z, "soulfire:chiseled_soul_bricks")
        elif z in (2, 15, 23, 36) or near_tnt(19, z):
            doc.set(19, 3, z, "soulfire:soulfire_lamp" if z in (2, 15, 23, 36) else "soulfire:soul_bricks")
        else:
            doc.set(19, 1, z, "soulfire:soul_bricks")
            doc.set(19, 2, z, "minecraft:soul_fire")
            doc.set(19, 3, z, "soulfire:soul_grate", {"waterlogged": "false"})

    # West & East avenues (z=18..20, x=2..15 & x=23..36)
    for x in list(range(2, 16)) + list(range(23, 37)):
        for z in (18, 20):
            if doc.name(x, 3, z) != "minecraft:air":
                doc.set(x, 3, z, "soulfire:chiseled_soul_bricks" if x % 4 == 0 else "soulfire:soul_bricks")
        # Center line z=19
        if (x, 19) in tnt_spots:
            doc.set(x, 3, 19, "soulfire:chiseled_soul_bricks")
        elif x in (2, 15, 23, 36) or near_tnt(x, 19):
            doc.set(x, 3, 19, "soulfire:soulfire_lamp" if x in (2, 15, 23, 36) else "soulfire:soul_bricks")
        else:
            doc.set(x, 1, 19, "soulfire:soul_bricks")
            doc.set(x, 2, 19, "minecraft:soul_fire")
            doc.set(x, 3, 19, "soulfire:soul_grate", {"waterlogged": "false"})

    # 3. Concentric Soul Bricks Combat Ring connecting the 8 inner pillars (radius ~13.3..14.8 on Y=3)
    for x in range(3, 36):
        for z in range(3, 36):
            if x in (18, 19, 20) or z in (18, 19, 20):
                continue
            r = math.hypot(x - cx, z - cz)
            if 13.4 <= r <= 14.7 and doc.name(x, 3, z) in BLACKSTONE_MASONRY:
                doc.set(x, 3, z, "soulfire:soul_bricks")
    # 4 diagonal sanctuary floor accent lamps around the altar court
    for lx, lz in [(14, 14), (24, 14), (14, 24), (24, 24)]:
        if doc.name(lx, 3, lz) in BLACKSTONE_MASONRY or doc.name(lx, 3, lz) == "minecraft:soul_soil":
            doc.set(lx, 3, lz, "soulfire:soulfire_lamp")

    # 4. 8 Monumental Inner Colonnade Pillars (2x2 shafts, Y=4..12, topped by soul_fire @ Y=13)
    pillar_origins = [
        (14, 9), (23, 9),
        (9, 14), (28, 14),
        (9, 23), (28, 23),
        (14, 28), (23, 28),
    ]
    for ox, oz in pillar_origins:
        for dx in (0, 1):
            for dz in (0, 1):
                px, pz = ox + dx, oz + dz
                doc.set(px, 4, pz, "soulfire:chiseled_soul_bricks")
                for y in (5, 6, 7):
                    doc.set(px, y, pz, "soulfire:soul_veined_basalt", {"axis": "y"})
                # Y=8 remains bone_block
                doc.set(px, 9, pz, "soulfire:soul_bricks")
                # Y=10 remains crying_obsidian
                doc.set(px, 11, pz, "soulfire:soul_veined_basalt", {"axis": "y"})
                doc.set(px, 12, pz, "soulfire:chiseled_soul_bricks")  # burns soul_fire @ Y=13 permanently!

    # 5. Outer Perimeter Rim (Y=4..5): Soul Brick Walls, Soul Bricks inner curb & Soul Brick Slab accents
    for pos, st in list(doc.grid.items()):
        x, y, z = pos
        if y == 5 and state_name(st) == "minecraft:polished_blackstone_brick_wall":
            doc.set(x, y, z, "soulfire:soul_brick_wall", state_props(st))
    # Inner rim curb on Y=4 (radius 15.2..16.5) -> soul_bricks; top outer edge ledges -> soul_brick_slab where clear above
    for x in range(1, 38):
        for z in range(1, 38):
            r = math.hypot(x - cx, z - cz)
            if 15.0 <= r <= 16.5 and doc.name(x, 4, z) == "minecraft:polished_blackstone_bricks":
                doc.set(x, 4, z, "soulfire:soul_bricks")
                if doc.name(x, 5, z) == "minecraft:air" and (x + z) % 3 == 0:
                    doc.set(x, 5, z, "soulfire:soul_brick_slab", {"type": "bottom", "waterlogged": "false"})

    # 6. Four Cardinal Triumphal Entrance Gateways (high clerestory arches at Y=9..10 — 5 blocks above floor!)
    #    - Gate twin pillars -> chiseled plinth + soul_veined_basalt shafts + soulfire_lamp capital
    #    - Overhead clerestory arch (Y=9..10) -> soul_glass keystone + soul_glass_pane transoms + soul_bricks cornice
    #      High overhead so combat & movement underneath are 100% unobstructed and exploit-free!
    gate_configs = [
        # (pillar1_xz, pillar2_xz, arch_3_xz)
        ((17, 1), (21, 1), [(18, 1), (19, 1), (20, 1)]),      # North gate
        ((17, 37), (21, 37), [(18, 37), (19, 37), (20, 37)]), # South gate
        ((1, 17), (1, 21), [(1, 18), (1, 19), (1, 20)]),      # West gate
        ((37, 17), (37, 21), [(37, 18), (37, 19), (37, 20)]), # East gate
    ]
    for p1, p2, arch_pts in gate_configs:
        for px, pz in (p1, p2):
            doc.set(px, 4, pz, "soulfire:chiseled_soul_bricks")
            for y in (5, 7, 8):
                doc.set(px, y, pz, "soulfire:soul_veined_basalt", {"axis": "y"})
            # Y=6 & Y=9 remain bone_block
            doc.set(px, 10, pz, "soulfire:soulfire_lamp")
            # Y=11 remains soul_lantern
        # High clerestory stained-glass transom (Y=9) & soul_bricks lintel (Y=10) + soul_brick_slab crown (Y=11)
        for idx, (ax, az) in enumerate(arch_pts):
            if idx == 1:
                doc.set(ax, 9, az, "soulfire:soul_glass")
                doc.set(ax, 10, az, "soulfire:chiseled_soul_bricks")
            else:
                doc.set(ax, 9, az, "soulfire:soul_glass_pane", {
                    "north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"
                })
                doc.set(ax, 10, az, "soulfire:soul_bricks")
            doc.set(ax, 11, az, "soulfire:soul_brick_slab", {"type": "bottom", "waterlogged": "false"})


NEW_BLOCKS = [
    "soulfire:soul_bricks",
    "soulfire:soul_brick_stairs",
    "soulfire:soul_brick_slab",
    "soulfire:soul_brick_wall",
    "soulfire:chiseled_soul_bricks",
    "soulfire:soul_glass",
    "soulfire:soul_glass_pane",
    "soulfire:soulfire_lamp",
    "soulfire:soul_grate",
    "soulfire:soul_veined_basalt",
]

VALID_SOUL_FIRE_BASE = {
    "minecraft:soul_soil",
    "minecraft:soul_sand",
    "soulfire:soul_bricks",
    "soulfire:chiseled_soul_bricks",
}


def verify_doc(fname: str, doc: StructureDoc) -> None:
    counts = collections.Counter(st[0] for st in doc.grid.values())
    # Verify every soul_fire sits on a valid soul_fire_base_blocks
    for (x, y, z), st in doc.grid.items():
        if st[0] == "minecraft:soul_fire":
            below = doc.name(x, y - 1, z)
            assert below in VALID_SOUL_FIRE_BASE, f"{fname}: soul_fire at {(x,y,z)} sits on invalid base {below}"
        if st[0] == "minecraft:tnt":
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        if dx == dy == dz == 0:
                            continue
                        nb = doc.name(x + dx, y + dy, z + dz)
                        assert nb != "minecraft:soul_fire", f"{fname}: soul_fire adjacent to TNT at {(x,y,z)}!"
    missing = [b for b in NEW_BLOCKS if counts[b] == 0]
    assert not missing, f"{fname}: missing new building blocks {missing}"
    print(f"\n=== {fname} ({doc.size[0]}x{doc.size[1]}x{doc.size[2]}) ===")
    total_new = sum(counts[b] for b in NEW_BLOCKS)
    print(f"  Total new building blocks placed: {total_new}")
    for b in NEW_BLOCKS:
        print(f"    {counts[b]:4d}  {b}")


def main() -> None:
    BACKUP_DIR.mkdir(parents=True, exist_ok=True)
    jobs = [
        ("crying_soul_tower.nbt", upgrade_small_tower),
        ("crying_soul_tower_grand.nbt", upgrade_grand_tower),
        ("crying_soul_tower_spawner.nbt", upgrade_grand_tower),
        ("soul_sovereign_arena.nbt", upgrade_boss_arena),
    ]
    for fname, fn in jobs:
        target = STRUCT_DIR / fname
        backup = BACKUP_DIR / fname
        if not backup.exists():
            shutil.copy2(target, backup)
        # Always upgrade cleanly from the original backup so running the script is idempotent!
        doc = StructureDoc(backup)
        fn(doc)
        doc.save(target)
        # Re-read back from disk to validate round-trip integrity!
        reloaded = StructureDoc(target)
        verify_doc(fname, reloaded)


if __name__ == "__main__":
    main()
