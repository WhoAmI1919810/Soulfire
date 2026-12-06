# Soulfire (魂焰) — Architecture & State Machine Specification

> **Design Rule**: Every stateful gameplay mechanism in `soulfire` is specified as an explicit finite state machine (FSM) with well-defined data ownership, transition guards, anti-recursion invariants, chunk-unload / cross-dimension persistence, and client synchronization contracts **before** implementation.

---

## 1. Core Gameplay Loop Overview

```mermaid
flowchart LR
    A["Natural Soul Fire / Soul Sand Valley<br/>(Arrow through Soul Fire / Throw-in Infusion)"] --> B["Apply Soul Burn (魂燃)<br/>Cold flame • Penetrates fireImmune • No block grief"]
    B --> C{"Combat Interactions"}
    C -->|"Soul Fireball / Soul Staff Shift+Click"| D["Soul Burst (魂焰迸裂)<br/>Cash-out DoT + AoE Spread"]
    C -->|"Target on Soul Sand"| E["Heavy Slow + Enderman Teleport Lock"]
    C -->|"Kill Soul Burning Mob"| F["Drop Soul Embers (余魂微粒)"]
    C -->|"Kill Cindered Skeleton"| G["Purify Ash Pile (防止复燃)"]
    C -->|"Shatter Soul Blaze Shield"| H["Loot Soul Blaze Rod (灵魂烈焰棒)"]
    F --> I["Auto-Charge Soul Anchor / Soul Brazier / Soul Lantern"]
    H --> J["Craft Soul Staff / Anchor / Vent / Sensor / Eye / Potions"]
    K["Crying Obsidian above Soul Brazier"] -->|"Purple Tear Catalysis"| L["Crying Soul Crystal (泣魂晶)"]
    L --> I
    L --> J
```

---

## 2. SM-1: Soul Burn (`soulfire:soul_burn`) & Soul Burst (`魂焰迸裂`)

### 2.1 Data Ownership & Attachment Schema
- **NeoForge Attachment**: `ModAttachments.SOUL_BURN` (`AttachmentType<SoulBurnData>`) attached to `Entity`.
  - `int ticksRemaining` (`>= 0`): remaining Soul Burn duration in ticks.
  - `int burstCooldown` (`>= 0`): hard anti-recursion lockout after a Soul Burst (`30` ticks = 1.5s).
  - `boolean soulArrow` (`false` default): used on `AbstractArrow` entities infused by passing through Soul Fire or fired with `soulfire:soul_flame`.
  - `boolean reinforced` (`false` default): set when applied via Soul Aspect II or Soul Soil amplification.
- **Persistence**: Serialized via `Codec<SoulBurnData>` so relogging / chunk unload preserves active Soul Burn cleanly.
- **Network Sync (`SyncSoulBurnPayload`)**:
  - Client receives `(int entityId, int ticksRemaining, boolean soulArrow)`.
  - Sent via `PacketDistributor.sendToPlayersTrackingEntityAndSelf(...)` **only on transitions**:
    1. `0 -> >0` (ignition)
    2. `>0 -> 0` (extinguish / cash-out)
    3. `|syncedTicks - ticksRemaining| >= 40` (significant refresh)
    4. `PlayerEvent.StartTracking` (newly tracked entity with active Soul Burn or Soul Arrow)
  - Client decrements `ticksRemaining` smoothly locally for rendering and never spams per-tick packets.

### 2.2 State Transition Diagram

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> SOUL_BURNING : applySoulBurn(ticks)\n[!hasEffect(SOUL_WARD)]
    SOUL_BURNING --> SOUL_BURNING : tick()\n[ticksRemaining > 0]
    SOUL_BURNING --> BURST_CASHOUT : hit by SoulFireball OR SoulStaff Shift+RClick\n[burstCooldown == 0]
    BURST_CASHOUT --> IDLE : ticksRemaining=0, burstCooldown=30\nAoE spread to targets with burstCooldown==0
    SOUL_BURNING --> EXPIRED : ticksRemaining == 0 OR hasEffect(SOUL_WARD)
    EXPIRED --> IDLE
    SOUL_BURNING --> DEATH_HARVEST : LivingDeathEvent\n[Mob entity]
    DEATH_HARVEST --> [*] : spawn 1..3 SoulEmberEntity
```

### 2.3 Tick Semantics & Invariants
1. **Cold Flame Rules**:
   - **Never** sets nearby blocks on fire.
   - **Never** damages `ItemEntity`s (handled explicitly in `SoulWorldInfusionHandler`).
   - **Rain does NOT extinguish** Soul Burn.
   - **Deep water (`isInWater()`)** accelerates decay by `-2` extra ticks/tick (still slower to douse than ordinary fire).
   - **`soulfire:soul_ward` MobEffect** immediately extinguishes Soul Burn and blocks re-application.
2. **Damage Cadence**:
   - Every `20` ticks while `ticksRemaining > 0`:
     - Uses custom `DamageType` `soulfire:soul_burn` (data-driven JSON, bypasses vanilla `fireImmune()`).
     - Base damage: `1.5F` (`2.0F` if `reinforced`).
     - **Nether Cold-Flame Penetration**: If `entity.fireImmune()` is `true` (Blaze, Piglin Brute, Zombified Piglin, Wither Skeleton, Magma Cube, etc.), deals `2.5F` (`3.0F` if `reinforced`)!
3. **Soul Sand / Soul Soil Terrain Synergy**:
   - Checked on `entity.getBlockPosBelowThatAffectsMyMovement()` and `entity.blockPosition().below()`:
   - **On `minecraft:soul_sand`**: applies `MobEffects.MOVEMENT_SLOWDOWN` (amplifier `1`, duration `35t`, ambient) AND blocks `EntityTeleportEvent.EnderEntity` (Endermen / Shulkers cannot teleport away while Soul Burning on Soul Sand!).
   - **On `minecraft:soul_soil`**: expands Soul Burst AoE radius from `3.5` blocks to `5.0` blocks and emits extra cyan soul particles.
4. **Anti-Recursion Invariant (`SoulBurst`)**:
   - A `SoulBurst` can **ONLY** trigger if `target.ticksRemaining > 0 && target.burstCooldown == 0`.
   - Upon triggering:
     - `burstDamage = clamp((ticksRemaining / 20.0f) * 1.25f, 2.5f, 12.0f)`
     - Immediately set `ticksRemaining = 0` and `burstCooldown = 30` **BEFORE** applying AoE damage (prevents re-entrant stack overflow!).
     - Spreads `SoulBurn(100t)` and `4.0f` `soul_burn` damage to hostile/non-ally `LivingEntity` targets within radius `3.5` (or `5.0` on Soul Soil) whose `burstCooldown == 0`.
5. **Client Blue Flame Rendering (`EntityRenderDispatcherMixin`)**:
   - Injects at `TAIL` of `EntityRenderDispatcher.render(...)` (client-only).
   - If entity has client-synced `SoulBurn` (`ticksRemaining > 0`), renders a twin-layer animated fire billboard using vanilla's `minecraft:block/soul_fire_0` & `minecraft:block/soul_fire_1` sprites (scaled identically to vanilla entity flames), making Soul Burn 100% visually distinct from orange fire on every mob and player!

---

## 3. SM-2: Cross-Dimensional Soul Anchor (`soulfire:soul_anchor` + `SoulAnchorSavedData`)

### 3.1 Why Overworld `SavedData` Is Mandatory
A player bound to a `SoulAnchorBlock` in the Overworld (or Nether/End) will frequently die in **another dimension** or **thousands of blocks away** while the anchor's chunk is **unloaded**. Storing drops or charges only in `SoulAnchorBlockEntity` would fail whenever the chunk is unloaded.

Therefore, **Overworld `SoulAnchorSavedData`** is the single authoritative store:
- `Map<UUID, GlobalPos> bindings`: `playerUuid -> (dimension, BlockPos)`
- `Map<GlobalPos, AnchorVault> vaults`:
  - `int charges` (`0..4`)
  - `NonNullList<ItemStack> storedItems` (arbitrary list of preserved drops; supports multiple deaths without overwriting!)
  - `int storedXp` (accumulates `70%` of player's `totalExperience` on death)
  - `@Nullable UUID ownerUuid`
  - `boolean valid` (cleared if the anchor block is destroyed)

### 3.2 State Transition Diagram

```mermaid
stateDiagram-v2
    [*] --> UNCHARGED : Block Placed\n(charges=0, has_soul=false)
    UNCHARGED --> READY : Charge with Soul Blaze Powder /\nCrying Soul Crystal / Soul Ember\n(charges = 1..4)
    READY --> READY : Right-Click to Bind Player\nOR Add More Charge (max 4)\n[NEVER explodes in any dimension!]
    READY --> STORING_SOUL : Bound Player Dies (!keepInventory)\n[charges >= 1] -> charges -= 1,\nstore drops + 70% XP in SavedData
    STORING_SOUL --> STORING_SOUL : Bound Player Dies Again\n[charges >= 1] -> append drops + XP, charges -= 1
    STORING_SOUL --> READY : Right-Click Reclaim\n[charges >= 1] -> return items & XP
    STORING_SOUL --> UNCHARGED : Right-Click Reclaim\n[charges == 0] -> return items & XP
    READY --> DESTROYED : Block Broken -> invalidate vault
    STORING_SOUL --> DESTROYED : Block Broken -> spill all storedItems & XP safely!
```

### 3.3 Edge-Case & Safety Invariants
1. **No Dimension Explosion**: Unlike vanilla Respawn Anchor, right-clicking `SoulAnchorBlock` in Overworld, Nether, or End **never explodes**.
2. **`keepInventory` Guard**: If `level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)` is `true`, `LivingDropsEvent` and `LivingDeathEvent` **do NOT** intercept or consume a charge (prevents item duplication!).
3. **Chunk-Unload Sync**:
   - When a death occurs and the anchor's target `ServerLevel` has that chunk loaded, the block's `BlockState(CHARGES, HAS_SOUL)` updates immediately with cyan vortex particles and sound.
   - If the chunk was unloaded, `SoulAnchorSavedData` still records the drops and updated `charges`. The moment the chunk loads (`SoulAnchorBlockEntity.onLoad()` / periodic sync), `SoulAnchorBlockEntity` reconciles `BlockState` from `SoulAnchorSavedData`.
4. **Destruction Safety**: Breaking a `SoulAnchorBlock` while `has_soul=true` immediately pops ALL `storedItems` as `ItemEntity`s and spawns `ExperienceOrb`s for `storedXp`, then clears the vault so player loot can **never** be voided.
5. **Charging Channels**:
   - Right-click with `soul_blaze_powder` (`+1` charge, max `4`)
   - Right-click with `crying_soul_crystal` (`+2` charges, max `4`)
   - Right-click with charged `soul_lantern_item` (`+1` charge per lantern charge transferred)
   - Passive harvest: `SoulEmberEntity` within `16` blocks flies into the anchor; every `3` absorbed embers grants `+1` charge!

---

## 4. SM-3: Zero-GUI World Interactions (`魂火穿箭` + `丢物淬魂` + `紫泪淬火`)

### 4.1 Arrow-Through-Soul-Fire (`魂火穿箭`)
- On `EntityTickEvent.Post` for `AbstractArrow` (server-side, only if `!arrow.inGround && !isSoulArrow`):
  - Check `level.getBlockState(arrow.blockPosition())` (and slightly ahead along velocity).
  - If block is `minecraft:soul_fire` OR (`soulfire:soul_brazier` with `LIT == true`):
    - Set `SoulBurnAttachment.soulArrow = true`, sync to tracking clients, clear vanilla orange fire (`arrow.clearFire()`), play subtle `SOUL_ESCAPE` sound.
- On `LivingIncomingDamageEvent` when `directEntity instanceof AbstractArrow` with `soulArrow == true`:
  - Apply `SoulBurn(120t)` to hit entity and trigger Soul Blaze shield break if applicable.

### 4.2 Throw-Into-Soul-Fire Infusion (`丢物淬魂`)
- **Attachment**: `ModAttachments.ITEM_INFUSION` (`int progressTicks`, `int graceTicks`).
- **Cold-Flame Item Protection**:
  - On `EntityInvulnerabilityCheckEvent` / `ItemEntity` hurt guard: if an `ItemEntity` is inside `minecraft:soul_fire` or on a lit `soulfire:soul_brazier` (or has `graceTicks > 0`), damage from `IN_FIRE` / `ON_FIRE` / `LAVA` (only fire types, NOT lava!) is cancelled!
- **Infusion FSM** (runs on `ItemEntity` server tick):
  - `IDLE`: check every `2` ticks whether item is in (`minecraft:soul_fire` above `minecraft:soul_soil`) OR directly inside/above lit `soulfire:soul_brazier` AND `SoulInfusionRecipes.findResult(stack)` is present.
  - `INFUSING (progressTicks 1..39)`: dampens velocity, floats upward gently, spawns spiral `SOUL_FIRE_FLAME` particles. If item moves out of valid soul fire, resets `progressTicks = 0 -> IDLE`.
  - `COMPLETE (progressTicks == 40)`: replaces stack in-place (1:1 preserving stack count!), sets `graceTicks = 60`, imparts gentle upward pop (`vy = 0.24`), spawns cyan burst + `SOUL_ESCAPE` sound.
- **Infusion Recipes**:
  - `minecraft:fire_charge` → `soulfire:soul_fire_charge`
  - `minecraft:torch` → `minecraft:soul_torch`
  - `minecraft:lantern` → `minecraft:soul_lantern`
  - `minecraft:sand` → `minecraft:soul_sand`
  - `minecraft:blaze_powder` → `soulfire:soul_blaze_powder`
  - `minecraft:amethyst_shard` → `soulfire:soul_ember_dust`
  - `minecraft:beef / porkchop / chicken / mutton / rabbit / cod / salmon` → `soulfire:soul_seared_meat`

### 4.3 Crying Obsidian Tear Catalysis (`紫泪淬火`)
- **Primary (Deterministic & Hopper-Automatable)**: `SoulBrazierBlockEntity` server tick:
  - States: `DORMANT (lit=false)` → `LIT_NORMAL` → `CATALYZING (cryProgress 0..240)` → `CRYSTALLIZED`.
  - Every `20` ticks when `lit=true`, scans `y+1`, `y+2`, `y+3` directly above brazier:
    - Requires the first non-air block within `1..3` blocks above to be `minecraft:crying_obsidian` (with air between).
  - While `CATALYZING`:
    - Increments `cryProgress` by `+1` per tick (`+40` jump whenever a `SoulEmberEntity` is absorbed!).
    - Every `8` ticks spawns `DRIPPING_OBSIDIAN_TEAR` beneath the Crying Obsidian and `SOUL_FIRE_FLAME` rising from the brazier.
    - At `cryProgress >= 240` (12 seconds): resets `cryProgress = 0`, inserts `1x soulfire:crying_soul_crystal` into the brazier's 1-slot `ItemStackHandler` (if space available; updates `HAS_CRYSTAL=true`), otherwise pops the crystal out gently above the brazier.
    - Exposes `Capabilities.ItemHandler.BLOCK` (extract-only from bottom/sides) so a **vanilla Hopper underneath automates Crying Soul Crystal farming** cleanly!
- **Secondary (Natural World Discovery)**:
  - Every `40` ticks around a player near Soul Fire, checks a tiny bounded scan for `crying_obsidian` suspended `1..3` blocks directly over natural `minecraft:soul_fire` on `minecraft:soul_soil`; accumulates catalysis progress in a lightweight bounded map (evicted cleanly) and crystallizes a `crying_soul_crystal` right out of the flame!

---

## 5. SM-4: Soul Blaze (`soulfire:soul_blaze`) AI State Machine

### 5.1 Synced Entity Data
- `DATA_AI_STATE` (`int`): `0=HOVER_IDLE`, `1=SHIELDED_COMBAT`, `2=VOLLEY_CAST`, `3=SOUL_DRAIN`, `4=SHIELD_BROKEN`
- `DATA_SHIELD_ACTIVE` (`boolean`, default `true`)
- `DATA_DRAIN_TARGET_ID` (`int`, default `-1`; rendered as a cyan-purple Soul Drain beam on client!)

### 5.2 State Transition Diagram

```mermaid
stateDiagram-v2
    [*] --> SHIELDED_COMBAT : Spawn\n(shieldActive=true)
    SHIELDED_COMBAT --> VOLLEY_CAST : attackCooldown==0 & target in 24m
    VOLLEY_CAST --> SHIELDED_COMBAT : fired 3 SoulFireballs (6t apart)\n[shieldActive]
    VOLLEY_CAST --> SHIELD_BROKEN : fired 3 SoulFireballs\n[!shieldActive]
    SHIELDED_COMBAT --> SHIELD_BROKEN : Hit by SoulBurn OR Deflected SoulFireball\nOR Soul Flame Arrow / Soul Aspect
    VOLLEY_CAST --> SHIELD_BROKEN : Shield Broken!
    SHIELD_BROKEN --> SHIELDED_COMBAT : shieldRecoverTicks reaches 0 (160t)
    SHIELDED_COMBAT --> SOUL_DRAIN : hp < 50% & drainCooldown==0\n& undead ally within 12m
    SHIELD_BROKEN --> SOUL_DRAIN : hp < 50% & drainCooldown==0\n& undead ally within 12m
    SOUL_DRAIN --> SHIELDED_COMBAT : Channel completes (60t)\nheals +8 HP total
    SOUL_DRAIN --> SHIELD_BROKEN : Interrupted! (SoulBurn / Deflected Fireball / >=6 dmg)\nStun 30t + shatter shield!
```

### 5.3 Combat Invariants
- While `shieldActive == true`: non-soul damage is multiplied by `0.40F` (60% reduction) with cyan shield spark feedback.
- `SoulFireballEntity` can be **deflected** by player melee attack (`hurt()` flips velocity vector toward owner & marks `deflected = true`), dealing `10.0F` soul damage + instant shield shatter if it hits a `SoulBlazeEntity`!
- `SoulFireballEntity` impact spawns a `60`-tick (3s) non-destructive cyan flame ring (`AreaEffectCloud` / custom flame particles) that applies `SoulBurn(80t)` to entities stepping in without grieving blocks.

---

## 6. SM-5: Cindered Skeleton (`soulfire:cindered_skeleton`) State Machine

### 6.1 Synced Entity Data
- `DATA_PHASE` (`int`): `0=ALIVE`, `1=ASH_PILE`, `2=REVIVING`
- `DATA_ASH_TICKS` (`int`, `0..100`)

### 6.2 State Transition Diagram

```mermaid
stateDiagram-v2
    [*] --> ALIVE
    ALIVE --> PURIFIED_DEAD : Lethal damage WHILE Soul Burning\nOR fatal SoulBurn damage\nOR standing in Soul Fire
    ALIVE --> ASH_PILE : Lethal physical/normal damage\n[!Soul Burning]\nhealth=1, ashTicks=100, shrink hitbox
    ASH_PILE --> PURIFIED_DEAD : Ignited by Soul Fire / Soul Burn /\nSoul Arrow / Soul Staff / Soul Vent /\nSoul Flint & Steel (bonus crystal drop!)
    ASH_PILE --> REVIVING : ashTicks reaches 0 (5 seconds)
    REVIVING --> ALIVE : reviveTicks reaches 0 (20t)\nrestore 60% maxHP + ash burst
    PURIFIED_DEAD --> [*] : Cyan star explosion + Soul Ember Dust + Crystal chance
```

### 6.3 Safety Invariants
- While in `ASH_PILE`:
  - `isPushable() = false`, movement vector zeroed, AI goals paused (`!isAlivePhase()`), bounding box shrunk to low ash mound (`0.8 x 0.45`).
  - Normal non-soul hits are absorbed (`return false`) with gray ash clink particles so players immediately learn physical damage cannot finish the ash pile.
  - Void damage (`DamageTypeTags.BYPASSES_INVULNERABILITY`) and Creative `/kill` still bypass cleanly so mobs never become unkillable bugs!

---

## 7. SM-6: Utility, Redstone & Enchantment Subsystems

### 7.1 `SoulBrazierBlock` (`LIT`, `HAS_CRYSTAL`)
- **Repel Aura** (every `20t` when `LIT`): gently steers `Phantom` and non-brute `Piglin` away within `24m`.
- **Comfort & Mending Aura** (every `40t` when `LIT`): players within `8m` receive `Soul Comfort` (slight movement grace + repairs `1` durability on damaged Mending equipment when `storedEmberEnergy > 0` or slowly passively).
- **Catalysis**: see SM-3.3.

### 7.2 `SoulFlameVentBlock` (`FACING`, `POWERED`)
- Triggered by `neighborChanged` / `onPlace` redstone signal.
- While `POWERED`: every `5` ticks ray-marches `1..4` blocks in `FACING`, stops on the first collision-solid block, emits cyan jet particles, and every `15` ticks applies `SoulBurn(60t)` + `1.5F` `soul_burn` damage to `LivingEntity`s inside the beam.
- **Invariant**: NEVER damages `ItemEntity` or `ExperienceOrb`, NEVER ignites blocks → ideal vanilla-plus mob-farm finisher!

### 7.3 `SoulSensorLanternBlock` (`MODE`, `LIT`, `HANGING`)
- `MODE` cycles via Shift+Right-Click: `ALL` → `PLAYERS` → `MONSTERS` → `ALL`.
- `SoulSensorLanternBlockEntity` scans `8.0` block sphere every `5` ticks:
  - Filters matching non-spectator entities.
  - Computes analog redstone power `1..15` inversely proportional to nearest entity distance (`0` if none).
  - Updates `LIT = (power > 0)` and calls `level.updateNeighborsAt` **only when `power` changes** (zero redstone lag!).

### 7.4 `SoulRunedObsidianBlock` (`ACTIVATED`)
- Switches between purple weeping runes (`activated=false`) and ignited cyan soulfire runes (`activated=true`) via redstone power or empty-hand Shift+Right-Click when unpowered.

### 7.5 Enchantments & Anvil Upgrade (`soulfire:soul_aspect`, `soulfire:soul_flame`)
- Defined via 1.21.1 data-driven JSON (`data/soulfire/enchantment/soul_aspect.json`, `soul_flame.json`), mutually exclusive with vanilla `minecraft:fire_aspect` and `minecraft:flame`.
- **`AnvilUpdateEvent` Upgrade Path**:
  - Left: Sword/Book with `minecraft:fire_aspect` (`lvl`) + Right: `soulfire:soul_blaze_rod` (or `crying_soul_crystal`) → Output: replaces `fire_aspect` with `soulfire:soul_aspect` at the same level (XP cost `5 * lvl`).
  - Left: Bow/Book with `minecraft:flame` + Right: `soulfire:soul_blaze_rod` (or `crying_soul_crystal`) → Output: replaces `flame` with `soulfire:soul_flame` (XP cost `6`).

### 7.6 Worldgen (`crying_soul_tower`)
- Spawns in `minecraft:soul_sand_valley` (`data/soulfire/worldgen/structure/crying_soul_tower.json` + `structure_set` + `template_pool` + `data/soulfire/structure/crying_soul_tower.nbt`).
- Biome modifier (`data/soulfire/neoforge/biome_modifier/spawn_soul_sand_valley.json`) adds `SoulBlazeEntity` (weight `12`, min `1`, max `2`) and `CinderedSkeletonEntity` (weight `25`, min `1`, max `3`) to `minecraft:soul_sand_valley`.
