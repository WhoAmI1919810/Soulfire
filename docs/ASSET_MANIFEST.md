# Soulfire (魂焰) — Asset & Structure Contract Manifest

This manifest defines the **exact** resource paths, dimensions, UV contracts, blockstate/model filenames, and structure NBT contract shared between placeholder assets, Java rendering code, and high-craft asset replacements.

## 1. Visual Art Direction (Vanilla-Plus Mojang / Jappa Style)
- **Palette**:
  - **Soul Cyan (Primary Glow)**: `#c4ffff` (white-cyan core), `#49f0ff` (bright soul fire), `#1cb6d6` (mid cyan), `#0e6c88` (deep teal shadow)
  - **Crying Obsidian Purple (Secondary Accent)**: `#e19bff` (tear highlight), `#9b42e8` (glowing tear), `#591d94` (deep violet), `#241436` (dark obsidian tint)
  - **Charred Basalt / Obsidian Stone**: `#3d3b47` (highlight), `#26232e` (mid), `#14101c` (deep obsidian), `#0b0912` (crevice)
  - **Bone / Ash (Cindered Skeleton)**: `#dad7ce` (bleached bone), `#9e9a92` (ash gray), `#4f4c4a` (charred soot)
- **Style**: Crisp Minecraft 16x16 pixel art with clean pixel shading, subtle dithering/edges matching Mojang's Jappa 1.14+ vanilla textures (no blurry gradients, no anti-aliased noise, clean alpha transparency on items & cutouts).

---

## 2. Block Textures (`src/main/resources/assets/soulfire/textures/block/`) — All `16x16` RGBA PNG
| File | Usage | Notes |
|---|---|---|
| `soul_anchor_bottom.png` | Soul Anchor bottom | Dark obsidian stonework with faint violet cracks |
| `soul_anchor_side.png` | Soul Anchor side pedestal | Carved obsidian pillars with weeping purple runes & dark socket recesses |
| `soul_anchor_top.png` | Soul Anchor top basin | Recessed obsidian bowl with carved soul circle |
| `soul_anchor_charge.png` | Soul Anchor glowing cyan charge bars/crystals | Emissive cyan crystal strips (`#49f0ff` / `#c4ffff`) on dark rim |
| `soul_anchor_soul_core.png` | Floating stored soul orb inside Soul Anchor | Swirling bright cyan + violet energy core |
| `soul_brazier_side.png` | Soul Brazier basin exterior | Basalt & crying obsidian clawed rim with purple tear inlays |
| `soul_brazier_top.png` | Soul Brazier interior ash/soul-soil bed | Dark charred soul soil with glowing blue embers |
| `soul_brazier_bottom.png` | Soul Brazier underside | Carved dark basalt base |
| `soul_brazier_crystal.png` | Crystallized Crying Soul Crystal cluster in basin | Faceted glowing purple-cyan crystal |
| `soul_flame_vent_side.png` | Soul Flame Vent sides | Reinforced basalt-iron casing with purple obsidian rivets |
| `soul_flame_vent_back.png` | Soul Flame Vent back/redstone intake | Basalt casing with redstone/soul conduit socket |
| `soul_flame_vent_front.png` | Soul Flame Vent front nozzle (OFF) | Dark iron/obsidian grate nozzle |
| `soul_flame_vent_front_active.png` | Soul Flame Vent front nozzle (POWERED) | Nozzle glowing fiercely with cyan soul flame inside |
| `soul_sensor_lantern.png` | Soul Sensor Lantern cage + dormant eye | Iron/obsidian lantern frame with dimmed violet-teal core |
| `soul_sensor_lantern_lit.png` | Soul Sensor Lantern cage + active glowing cyan eye | Same frame with blazing bright cyan pupil/core |
| `soul_rod.png` | Soul Rod (`16x16` UV strip like `end_rod.png`) | Slender glowing cyan soul blaze shaft + crying obsidian collar base |
| `soul_runed_obsidian.png` | Soul Runed Obsidian (OFF / purple tear) | Obsidian carved with glowing weeping purple runes |
| `soul_runed_obsidian_activated.png` | Soul Runed Obsidian (ON / cyan soulfire) | Same carvings ignited with blazing cyan soulfire runes |

---

## 3. Item Textures (`src/main/resources/assets/soulfire/textures/item/`) — All `16x16` RGBA PNG (transparent background)
| File | Item ID | Visual Design |
|---|---|---|
| `soul_blaze_rod.png` | `soulfire:soul_blaze_rod` | Crystalline dark-teal & blazing cyan Blaze Rod with floating sparks |
| `soul_blaze_powder.png` | `soulfire:soul_blaze_powder` | Pile of luminous electric-cyan soul powder |
| `crying_soul_crystal.png` | `soulfire:crying_soul_crystal` | Faceted translucent crystal blending crying-obsidian violet base into cyan tip |
| `soul_ember_dust.png` | `soulfire:soul_ember_dust` | Pale ghostly cyan-gray ash & glowing ember specks |
| `soul_fire_charge.png` | `soulfire:soul_fire_charge` | Cracked dark obsidian orb glowing cyan from the core |
| `soul_flare_rocket.png` | `soulfire:soul_flare_rocket` | Sleek dark-paper firework rocket banded with glowing cyan soul powder |
| `eye_of_soul.png` | `soulfire:eye_of_soul` | Piercing glowing cyan pupil framed in dark weeping violet sclera |
| `soul_staff.png` | `soulfire:soul_staff` | Tall diagonal scepter made of Soul Blaze Rod topped with Crying Obsidian & levitating cyan crystal |
| `soul_flint_and_steel.png` | `soulfire:soul_flint_and_steel` | Curved dark steel striker + glowing cyan soul-crystal flint |
| `soul_lantern_item.png` | `soulfire:soul_lantern_item` | Ornate handheld soul-catching lantern with bright blue spirit flame inside |
| `soul_seared_meat.png` | `soulfire:soul_seared_meat` | Rich seared steak rimmed with faint cyan soul-spice crust |

---

## 4. Entity Textures (`src/main/resources/assets/soulfire/textures/entity/`)
| File | Dimensions | UV Layout Contract |
|---|---|---|
| `soul_blaze.png` | `64x32` RGBA PNG | **Exact vanilla Blaze UV layout** (`BlazeModel`: head `8x8x8` at `(0,0)`, rods `2x8x2` at `(0,16)`). Deep charcoal-obsidian head with intense cyan glowing eyes & smoky blue-white floating rods + violet energy bands! |
| `cindered_skeleton.png` | `64x32` RGBA PNG | **Exact vanilla Skeleton UV layout** (`SkeletonModel`: head `(0,0)`, body `(16,16)`, arms `(40,16)`, legs `(0,16)`). Charred soot-blackened bones with glowing cyan soul cracks inside skull/ribcage! |
| `soul_ember.png` | `16x16` RGBA PNG | Soft glowing cyan-white floating wisp orb with wispy tail (billboard sprite). |

---

## 5. Custom 3D Block & Item JSON Models
### Blockstate & Model Contracts (`src/main/resources/assets/soulfire/`)
- `blockstates/soul_anchor.json` (multipart):
  - `models/block/soul_anchor_base.json` (carved obsidian altar pedestal + recessed top bowl, `0..16` x `0..13` x `0..16`)
  - `models/block/soul_anchor_charge_1.json` .. `soul_anchor_charge_4.json` (glowing cyan crystal inlays rising progressively around the 4 corners/sides)
  - `models/block/soul_anchor_soul_orb.json` (floating glowing cyan-violet cube/octahedron hovering above the altar at `y=13..16+`)
- `blockstates/soul_brazier.json` (multipart):
  - `models/block/soul_brazier_base.json` (3D footed obsidian/basalt fire basin with raised notched rim)
  - `models/block/soul_brazier_flame.json` (crossed animated `minecraft:block/soul_fire_0` flame planes inside the basin, `"render_type": "minecraft:cutout"`)
  - `models/block/soul_brazier_crystal.json` (3D diagonal purple-cyan crystal shards emerging from the basin)
- `blockstates/soul_flame_vent.json` (`facing`, `powered`):
  - `models/block/soul_flame_vent.json` (cube with recessed front nozzle frame)
  - `models/block/soul_flame_vent_active.json` (recessed glowing cyan nozzle)
- `blockstates/soul_sensor_lantern.json` (`lit`, `hanging` — detection `mode` is stored in BlockEntity):
  - `models/block/soul_sensor_lantern.json` & `soul_sensor_lantern_lit.json` (standing 3D lantern cage + top cap + glowing inner crystal eye)
  - `models/block/soul_sensor_lantern_hanging.json` & `soul_sensor_lantern_hanging_lit.json` (hanging chain variant)
- `blockstates/soul_rod.json` (`facing`):
  - `models/block/soul_rod.json` (3D End-Rod style pedestal collar + slender glowing cyan pillar)
- `blockstates/soul_runed_obsidian.json` (`activated`):
  - `models/block/soul_runed_obsidian.json` & `soul_runed_obsidian_activated.json` (cube_all)
- Item models (`models/item/`):
  - Block items inherit their respective block models (`soul_anchor_base`, `soul_brazier_base`, `soul_flame_vent`, `soul_sensor_lantern`, `soul_rod`, `soul_runed_obsidian`).
  - Handheld items (`soul_blaze_rod`, `soul_staff`) use `minecraft:item/handheld`; other items use `minecraft:item/generated`.
  - Spawn eggs (`soul_blaze_spawn_egg`, `cindered_skeleton_spawn_egg`) use `minecraft:item/template_spawn_egg`.

---

## 6. Worldgen Structure NBT Contract
- **Path**: `src/main/resources/data/soulfire/structure/crying_soul_tower.nbt`
- **Format**: Standard Minecraft 1.21.1 (`DataVersion: 3955`) GZip-compressed Structure NBT (`size`, `palette`, `blocks`, `entities`).
- **Dimensions**: Recommended `11 x 17 x 11` (compact enough to seat cleanly on uneven Soul Sand Valley terrain, grand enough to be a dramatic landmark!).
- **Architectural Theme**: A ruined, asymmetrical Nether watchtower rising out of Soul Sand & Soul Soil:
  - Foundation plinth: `minecraft:soul_sand`, `minecraft:soul_soil`, `minecraft:polished_basalt`, `minecraft:blackstone`, `minecraft:cracked_polished_blackstone_bricks`
  - Structural ribs & broken spire: `minecraft:basalt`, `minecraft:bone_block` (rib-like fossil arches!), `minecraft:blackstone_wall`, `minecraft:crying_obsidian` (embedded high in the spire arches!)
  - Focal centerpiece: A `soulfire:soul_brazier` (`lit=true`, `has_crystal=false`) directly beneath a suspended `minecraft:crying_obsidian` keystone (`2` blocks above!) so players **immediately witness Purple Tear Catalysis in the wild!**
  - Ruined shrine corner: A `soulfire:soul_anchor` (`charges=1`, `has_soul=false`), `soulfire:soul_rod` pillars, `soulfire:soul_runed_obsidian` accents, `minecraft:soul_lantern`, `minecraft:soul_fire` on `minecraft:soul_soil`, and a loot chest (`minecraft:chest` with `LootTable: "soulfire:chests/crying_soul_tower"`).
  - Strict block validity: ONLY valid Minecraft `1.21.1` vanilla block IDs & blockstate properties, plus exact `soulfire:*` block IDs & properties declared in Section 5 above!
