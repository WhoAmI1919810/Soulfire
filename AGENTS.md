# Soulfire Project Rules

## In-Game Copy & Tooltips (Vanilla+ Minimalist Style)

- **Zero mechanic tutorials outside Shift tooltips**:
  - Do NOT add mechanic introductions, keybind guides, or rule explanations to default (non-Shift) item hover tooltips. Keep non-Shift lines limited to intuitive state indicators (e.g., charge bar/counter) and the collapsed `Hold [Shift]` hint.
  - Do NOT emit instructional or mode-switch guide text via actionbar (`displayClientMessage`) or chat (e.g., "Right-Click to...", "reverted to Shift+Right-Click...", "still triggers Soul Burst").
- **Shift tooltips are evocative, not a wiki**:
  - Write brief, sensory, player-facing descriptions of *what the item does*, *how it feels*, and *how to trigger it* (covering all actual trigger paths, e.g., both plain Right-Click and Shift+Right-Click when applicable).
  - Do NOT dump encyclopedia specs, internal units, or formulas (`tick` counts, cooldown reduction formulas, exact shot rates, damage equations, or parenthetical edge-case clauses) into in-game tooltips.
- **Temporary testing exception (Soul Burst damage readout)**:
  - While the mod is still in gameplay testing, keep the Soul Burst damage feedback (`message.soulfire.staff_burst_feedback`). Do not expand this into tutorial copy; all existing test copy is scheduled for removal/rewrite once gameplay testing finishes.

## Confirmed Mod Design Guardrails

- **Structure-exclusive enchanted books**: Mod enchantment books (`soul_aspect`, `soul_flame`, `soul_reach`, and future mod-exclusive books) may ONLY generate in mod structure chests (`data/soulfire/loot_table/chests/crying_soul_tower.json`). Never add them to `data/minecraft/tags/enchantment/*` (`in_enchanting_table`, `tradeable`, `on_random_loot`, `non_treasure`), and keep Anvil direct conversion blocked for `Items.ENCHANTED_BOOK`.
- **Visible weapon attribute modifiers**: Any enchantment or mechanic that alters weapon damage (e.g., Soul Aspect melee reduction) must modify the item's attribute directly via `ItemAttributeModifierEvent` so the inventory Attack Damage line reflects the real number; add an `AttackEntityEvent` fallback when total damage clamps to `0` so status effects still apply.
- **Out-of-scope features**: Do NOT add food items, and do NOT reintroduce throw-into-Soul-Fire `ItemEntity` infusion/processing.
