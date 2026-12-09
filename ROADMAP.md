# JPoE — Architectural & Gameplay Roadmap

> Living roadmap for **JPoE (Java Path of Exile)** — 3D Isometric ARPG built with **Java 25**, **Spring Boot 4.0.10**, **Lombok**, **libGDX 1.14.2**, and **gdx-gltf 2.3.0**.

## Current Project Audit (Baseline)

### Complete / Functional Systems
- **3D PBR Gameplay Loop (`TwilightStrand3DScreen`) & 2.5D Fallback (`TwilightStrandScreen`)**: Playable Act 1 beach with 5 rigged/animated `.glb` models, 3D combat VFX, dynamic lighting, 2-phase Hillock boss, and Victory/Death loop.
- **Gothic HUD & UI (`PoeHudRenderer`, `InventoryOverlay`, `CharacterSheetOverlay`, `PassiveTreeOverlay`)**: Sculpted gothic bottom bar with live swirling Life/Mana globes, 6 assignable skill slots (`LMB/RMB/Q/W/E/R`), 10x5 matrix inventory grid, live socket/link UI, and top-right minimap + quests.
- **Spring Boot Headless Service Layer**: Clean separation between domain/services (`com.jpoe.domain`, `com.jpoe.service`, `com.jpoe.config`) and rendering/UI (`com.jpoe.game.*`).

### Incomplete / Absent Systems Identified
1. **Unified Modifier Engine**: Stat math was duplicated across `Player`, `CombatService`, `PassiveTotals`, and `SupportGemType` without a shared `FLAT/INCREASED/REDUCED/MORE/LESS/OVERRIDE` pipeline, damage conversion, or Energy Shield / Evasion / Block / Chaos / Cast Speed / Projectile / Duration / Aura Effect stats.
2. **Full Equipment System & Data-Driven Affixes**: Only 3 gear slots (`Weapon`, `Armor`, `Ring`), no 16 weapon/armour/accessory categories, no dual-wield/2H/shield validation, no tier-free `itemLevel` affix capacity brackets (`1–44`, `45–59`, `60+`), no non-recursive Prefix/Suffix amplification implicits, and no `Corruption Stone`.
3. **Tag-Driven Skill/Support System & Flat-Reservation Auras**: Skills lacked formal `SkillTag` sets, supports were hardcoded enum fields instead of tag-filtered modifiers, and there was no flat-mana-reservation Aura system.
4. **Data-Driven 600+ Node Passive Tree**: Tree was hardcoded to 18 Marauder nodes without YAML/JSON graph loading or zoom/pan viewport navigation.
5. **Progression, Monster Rarities & Character Persistence**: Single area without Normal/Magic/Rare monster modifiers, area difficulty progression, or character save/load persistence.

---

## Prioritized Implementation Roadmap

### Phase 1 — Core Modifier Engine & Full Attribute System `[PRIORITY: CRITICAL | COMPLEXITY: HIGH]`
- **Dependencies:** None (foundation for all subsequent phases).
- **Scope:**
  - `StatType`, `ModifierOp` (`FLAT`, `INCREASED`, `REDUCED`, `MORE`, `LESS`, `OVERRIDE`), `ModifierCondition`, `Modifier`, `ModifierContext`, `ModifierEngine`.
  - All attributes: STR/DEX/INT (with inherent bonuses), Life/Mana/Energy Shield, Armour/Evasion/Block, Physical/Fire/Cold/Lightning/Chaos damage & resistances, Attack/Cast Speed, Crit Chance/Multi, Move Speed, Life/Mana/ES Regen & Leech, AoE, Projectile Speed/Count, Skill Duration, Aura Effect/Area, Damage Conversion & Gain-as-Extra.
  - Deterministic damage & defence evaluation pipeline integrated into `Player` and `CombatService`.
- **Completion Criteria:** Engine compiles cleanly, integrates with `Player` & `CombatService`, all existing tests pass, and `ModifierEngineTest` verifies every operation, conversion clamping, conditional modifier, and determinism.
- **Status:** `[COMPLETED — Delivery 1]`

### Phase 2 — Data-Driven Equipment (16 Categories, 10 Slots), Tier-Free Item Level, Prefix/Suffix Amplification & Corruption Stone `[PRIORITY: CRITICAL | COMPLEXITY: HIGH]`
- **Dependencies:** Phase 1 (`ModifierEngine`, `Modifier`, `StatType`).
- **Scope:**
  - 16 equipment categories (`Helmet`, `Body Armour`, `Gloves`, `Boots`, `Ring` x2, `Amulet`, `Belt`, `1H Sword`, `2H Sword`, `Axe`, `Mace`, `Dagger`, `Wand`, `Staff`, `Bow`, `Shield`) across 10 paper-doll slots (`EquipmentLoadout`) with dual-wield / 2H / 1H+Shield / requirement validation.
  - YAML data configs (`item_level_rules.yml`, `item_bases.yml`, `affixes.yml`, `corruption_implicits.yml`) loaded by `ItemDataRegistry`.
  - Tier-free affixes; `itemLevel` governs max explicit prefix/suffix capacity (`1–44: 2/2`, `45–59: 3/3`, `60+: 4/4`); distinct `requiredLevel`.
  - Special base implicits (`50% increased Effect of Prefix/Suffix Modifiers` — e.g. Astral Plate, Celestial Ring) preserving original rolled values, computing effective values dynamically without recursion, and displaying both effective & original values in tooltips.
  - `Corruption Stone` adding/replacing 1 dedicated `corruptionImplicit` without blocking crafting/sockets/links/affixes; other crafting orbs preserve it.
  - Expanded Inventory paper-doll UI & enhanced tooltips.
- **Completion Criteria:** YAML registries load & validate; loadout rules, ilvl caps, amplification non-recursion, and Corruption Stone crafting pass automated unit tests (`EquipmentAndCraftingTest`); existing inventory & UI work seamlessly.
- **Status:** `[COMPLETED — Delivery 2]`

### Phase 3 — Tag-Driven Skills & Supports + Flat Mana Reservation Auras `[PRIORITY: HIGH | COMPLEXITY: MEDIUM-HIGH]`
- **Dependencies:** Phase 1 (`ModifierEngine`), Phase 2 (`EquipmentLoadout`).
- **Scope:**
  - `SkillTag` system (`ATTACK`, `SPELL`, `MELEE`, `PROJECTILE`, `AREA`, `MOVEMENT`, `AURA`, `FIRE`, `COLD`, `LIGHTNING`, `PHYSICAL`, `CHAOS`, `DURATION`, `CHANNELING`).
  - Data-driven `skills.yml`, `supports.yml`, and `auras.yml` with zero gem levels/XP.
  - Generic tag-based support compatibility & modifier injection into `ModifierEngine` (no per-combination Java classes).
  - Flat mana reservation Aura system (NO % reservation, NO reservation efficiency) with `AURA_EFFECT`, `AURA_AREA`, conditional `WITH_ACTIVE_AURA` interactions, clean activation/deactivation, and HUD Energy Shield + Mana Reservation + Aura bar integration.
- **Completion Criteria:** Tag filtering, support aggregation, flat mana reservation accounting, aura effect scaling, and toggle cleanup pass `SkillTagsAndAuraTest`.
- **Status:** `[COMPLETED — Delivery 3]`

### Phase 4 — Data-Driven 600+ Node Passive Skill Tree & Zoom/Pan Tree UI `[PRIORITY: HIGH | COMPLEXITY: HIGH]`
- **Dependencies:** Phase 1 (`ModifierEngine`), Phase 3 (`Aura` & `SkillTag` modifiers).
- **Scope:**
  - Data-driven YAML graph (`data/passive_tree.yml`) with **600+ allocatable nodes** (`Small`, `Notable`, `Keystone`) across 28+ thematic clusters (Physical, Elemental, Chaos, Melee, Projectiles, Spells, Crit, Weapon types, Dual Wield, Shields, Life, Mana, ES, Armour, Evasion, Resistances, Regen, Leech, Auras, Movement, Conversion, Duration, Conditionals) and 12+ build-defining Keystones.
  - Preserves existing starter IDs for full backward compatibility.
  - Automated graph validator (node count >= 600, unique IDs, symmetric edges, 100% BFS reachability from start, valid modifier definitions).
  - Upgraded `PassiveTreeOverlay` with smooth zoom, drag-pan, culling, and cluster titles.
- **Completion Criteria:** `PassiveTreeGraphTest` validates >= 600 reachable nodes, valid modifiers, and Keystone rules through `ModifierEngine`; existing passive tests pass.
- **Status:** `[COMPLETED — Delivery 4]`

### Phase 5 — Character Persistence, Monster Rarities (Normal/Magic/Rare/Boss), & Area Progression `[PRIORITY: MEDIUM-HIGH | COMPLEXITY: MEDIUM]`
- **Dependencies:** Phases 1–4.
- **Scope:**
  - Local character save/load persistence (`CharacterSaveService`) storing character class (Marauder), level, XP, passives, 10-slot equipment (including base affix rolls, corruption implicits, sockets/gems), inventory grid, hotbar, active auras, and unlocked areas.
  - Data-driven `areas.yml` & `monster_mods.yml` supporting Normal, Magic, Rare, and Unique Boss monsters with area-level-driven loot `itemLevel` and difficulty/reward scaling.
  - Title screen character select/create/load flow + tooltip gear comparison.
- **Completion Criteria:** Save/load round-trip preserves full item & character fidelity in `PersistenceAndProgressionTest`; Magic/Rare monsters spawn and scale loot properly.
- **Status:** `[COMPLETED — Delivery 5]`

### Future Backlog & Post-Core Evolution
- **Phase 6 — Skill Codex (`[K]`) with Focus Budget + Essence Stones & Link Resonances** `[PRIORITY: CRITICAL | COMPLEXITY: HIGH]`
  - **Dependencies:** Phases 1–5 (`ModifierEngine`, `SkillTag`, `ItemModifierEvaluator`, `CharacterSaveService`).
  - **Status:** `[COMPLETED — Deliveries 11–14]`
  - **Completed:**
    - Eliminated physical Skill/Support gem drops; implemented `[K]` `SkillCodexOverlay` + `SkillCodex` (`data/focus_rules.yml`, progressive slot costs `[0, 10, 25, 45, 70]`, deterministic level unlocks, Focus growth from equipment bases/affixes/corruptions/stones, graceful over-budget support deactivation preserving configuration).
    - Added 4 behavioral supports (`Concentrated Effect`, `Pierce`, `Chain`, `Pyre Conversion` -> 14 total supports in `data/supports.yml`).
    - Implemented Model 2 Equipment Sockets: 12 contextual **Essence Stones** (`data/essence_stones.yml` — Weapon vs Armour vs Shield effects) + 16 **Link Resonances** (`data/socket_resonances.yml`, including 4L signature Resonances **Blood Pact** `R-R-R-B`, **Arcane Guardian** `B-B-B-R`, **Phantom Hunter** `G-G-G-B`, **Sovereign Chorus** `B-B-R-G`, plus 2L/3L/6L Resonances) integrated natively into `ModifierEngine`, `InventoryOverlay`, `LootService`, `CharacterSaveService` (`schemaVersion: 2`), and `SkillCodexAndResonanceTest`.
- **Phase 7 — Campaign Expansion, New Maps, Monsters & Bosses** `[NEXT PRIORITY: CRITICAL | COMPLEXITY: HIGH]`
  - **Direction:** Consolidated project priority — expand playable areas beyond *The Twilight Strand*, introduce new enemy archetypes, boss encounters, and Lioneye's Watch town hub (NPC Skill Codex Trainer, Stash Tabs, Area Waypoints) before adding any new complex core systems.
- **Phase 8 — Shared Authoritative Client-Server Engine & LAN Co-op (Up to 4 Players, Configurable)** `[PRIORITY: HIGH | COMPLEXITY: HIGH]`
  - **Dependencies:** Phases 1–6 (headless deterministic services & atomic character persistence).
  - **Status:** `[CORE AUTHORITATIVE ENGINE & TCP/DISCOVERY LAYER COMPLETED — Delivery 10]`
  - **Completed:** `GameSessionServer` (shared SP/LAN authoritative core, configurable `maxPlayers: 4`, `LootAllocationMode` `FREE_FOR_ALL`/`SHORT_ALLOCATION`/`PERMANENT_ALLOCATION`, proximity Aura sharing via `AURA_AREA`/`AURA_EFFECT`, atomic player-to-player trade with rollback & anti-duplication, atomic disconnect persistence), `LanHostServer` (zero-dependency TCP compact snapshot & beacon server), `LanSessionAndMultiplayerTest` (passing).
  - **Remaining for Interactive LAN UI:** Title Screen Host/Join LAN browser modal + remote co-op player 3D actor interpolation in `TwilightStrand3DScreen`.
- **Phase 9 — Additional Playable Classes (Ranger, Witch, Duelist)**: Distinct starting positions on the 649-node Passive Tree and starting gear/skills.
- **Phase 10 — Dedicated 3D Weapon/Shield Visual Attachments & Status Ailments**:
  - **3D Dual Wield & Weapon/Shield Attachments:** `[COMPLETED — Delivery 6]` (`rightHandBone` + `leftHandBone`, all 10 3D weapon/shield models, alternating dual-wield swings & simultaneous 60%+60% dual-wield Cleave!).
  - **Remaining:** Status Ailment DoT systems (Ignite, Chill/Freeze, Shock, Poison/Bleed) wired into `ModifierEngine` duration & elemental/chaos scaling.
