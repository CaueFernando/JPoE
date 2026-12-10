# JPoE — Development Log

Chronological log of autonomous architectural deliveries, tests, and manual validation notes.

---

## Baseline (Pre-Session)
- **Branch:** `feature/autonomous-development`
- **State:** 42 Java files, 58 resource files, 3/3 unit tests passing (`JpoeServicesTest`). Playable 3D PBR & 2.5D Twilight Strand vertical slice with gothic HUD, 9 active skills, 6 support gems, 18-node Marauder passive tree, and basic matrix inventory.
- **Audit completed:** Documented architecture gaps, prioritized roadmap in `ROADMAP.md`, and ADRs in `DECISIONS.md`.

## Delivery 1 — Shared Modifier Engine, Skill Tags & Full Attribute System
- **Implemented:**
  - Created `ROADMAP.md` (including Offline Single-Player & LAN Co-op shared client-server directives), `DECISIONS.md` (ADRs 001–006), and `DEVELOPMENT_LOG.md`.
  - Added `com.jpoe.domain.SkillTag` (14 canonical tags) and attached tags to all `SkillType` entries.
  - Built deterministic `com.jpoe.engine.modifier.*` (`StatType`, `ModifierOp`, `ModifierCondition`, `Modifier`, `ModifierContext`, `DamageBreakdown`, `ModifierEngine`) supporting `FLAT`, `INCREASED`, `REDUCED`, `MORE`, `LESS`, `OVERRIDE`, conditional/tag filtering, PoE-order damage conversion with proportional >100% clamping, gain-as-extra scaling, resistance caps, armour/evasion formulas, and inherent STR/DEX/INT bonuses.
  - Integrated `ModifierEngine` into `Player`, `CombatService`, `Item.toModifiers()`, `PassiveNode.toModifiers()`, and `PassiveTreeService` (adding Energy Shield absorption/recharge, Evasion, Block Chance, Chaos Resistance, Cast Speed, Mana Leech, Projectile Count/Speed, Skill Duration, Aura Effect/Area, and Keystones such as Chaos Inoculation, Iron Reflexes, Zealot's Oath, Mind Over Matter, Elemental Overload).
- **Tests:** `mvn -o test` -> **7/7 passing** (`JpoeServicesTest`: 3/3, `ModifierEngineTest`: 4/4).
- **Manual Validation Needed:** Visual verification of live gameplay combat numbers & Energy Shield regeneration feel in 3D mode.

## Delivery 2 — Data-Driven 16-Category Equipment, 10-Slot Loadout, Tier-Free Item Level Capacity, Affix Amplification & Corruption Stone
- **Implemented:**
  - Added 4 YAML data registries under `src/main/resources/data/`: `item_level_rules.yml` (`1-44: 2/2`, `45-59: 3/3`, `60+: 4/4`), `item_bases.yml` (30 bases across all 18 `ItemCategory` types including *Astral Plate* and *Celestial Ring*), `affixes.yml` (33 tier-free prefixes & suffixes), and `corruption_implicits.yml` (14 Corruption Stone implicits).
  - Created `ItemCategory`, `EquipmentSlot` (10 independent slots including `RING_LEFT` & `RING_RIGHT`), `EquipmentLoadout` (validating Dual Wield, 2H, 1H+Shield, single 1H, requirements, and skill-weapon compatibility), `AffixCategory`, `AffixDefinition`, `RolledModifier`, `ItemBaseDefinition`, and non-recursive `ItemModifierEvaluator`.
  - Created `ItemDataRegistry` and `CraftingService` supporting Transmutation, Augmentation, Alchemy, Chaos, Exalted, Annulment, Divine, Scouring, Chromatic, Jeweller's, Fusing, and **Corruption Stone** (adds/replaces 1 dedicated `corruptionImplicit`, never consumes prefix/suffix or natural implicit slots, never locks crafting, preserved by all other orbs).
  - Upgraded `InventoryOverlay` with all 10 interactive paper-doll slots and enhanced tooltips showing `ilvl`, `Req Lv`, Natural Implicits, Corruption Implicit, dynamic effective amplified values, and `[ALT]` Original Base Rolls.
- **Tests:** `mvn -o test` -> **11/11 passing** (`JpoeServicesTest`: 3/3, `ModifierEngineTest`: 4/4, `EquipmentAndCraftingTest`: 4/4).
- **Manual Validation Needed:** Visual verification of the expanded 10-slot paper-doll layout and `[ALT]` tooltip rendering in-game.

## Delivery 3 — Tag-Driven Skill & Support Registry + Flat Mana Reservation Auras
- **Implemented:**
  - Added `src/main/resources/data/skills.yml` (9 levelless active skills with `SkillTag` sets), `supports.yml` (10 tag-filtered Support Gems emitting standard `Modifier`s — including Faster Casting, Multiple Projectiles, Void Manipulation, Increased Duration), and `auras.yml` (8 flat-mana-reservation Auras: Determination, Anger, Hatred, Grace, Wrath, Discipline, Clarity, Purity of Elements).
  - Created `SkillDefinition`, `SupportDefinition`, `AuraDefinition`, and `SkillAndAuraRegistry` (including LAN-ready `PartyAuraBundle` proximity aura sharing with `AURA_EFFECT` and `AURA_AREA` scaling).
  - Integrated strictly flat mana reservation (zero % reservation, zero reservation efficiency), aura activation/deactivation cleanup, conditional `WITH_ACTIVE_AURA` evaluation, and tag-filtered support aggregation directly into `Player` and `CombatService`.
  - Upgraded `PoeHudRenderer` (Energy Shield bar on Life Globe, Reserved Mana indicator on Mana Globe, Active Aura buff bar above center crest) and `CharacterSheetOverlay` (ES, Evasion, Block, Chaos Res, Reserved Mana, Aura Effect).
- **Tests:** `mvn -o test` -> **13/13 passing** (`JpoeServicesTest`: 3/3, `ModifierEngineTest`: 4/4, `EquipmentAndCraftingTest`: 4/4, `SkillTagsAndAuraTest`: 2/2).
- **Manual Validation Needed:** Visual verification of HUD Energy Shield bar, Reserved Mana display, and Active Aura buff row during live gameplay.

## Delivery 4 — Data-Driven 649-Node Passive Skill Tree & Zoom/Pan Constellation UI
- **Implemented:**
  - Created data-driven `src/main/resources/data/passive_tree.yml` containing **649 total nodes (648 allocatable)** organized across concentric highway rings, radial spokes, **52 thematic clusters** (covering Physical, Elemental, Chaos, Melee, Projectiles, Spells, Crit, all Weapon families, Dual Wield, Shields, Life, Mana, Energy Shield, Armour, Evasion, Resistances, Regen, Leech, Auras, Movement, Conversion, Duration, and Conditionals), and **12 build-defining Keystones** (including Resolute Technique, Blood Magic, Vaal Pact, Chaos Inoculation, Iron Reflexes, Mind Over Matter, Zealot's Oath, Elemental Overload, Point Blank, Acrobatics, Unwavering Stance, Aura Sovereign).
  - Upgraded `PassiveTreeService` to load exclusively from YAML, execute automated startup graph validation (`validateGraph()`: node count >= 600, unique IDs, symmetric edges, 100% BFS reachability), provide shortest-path queries (`findShortestPath`), and emit standard `Modifier`s into `ModifierEngine`.
  - Upgraded `PassiveTreeOverlay` & `TwilightStrand3DScreen` with mouse-wheel zoom (`0.22x`–`2.0x`), right-drag / WASD panning, `CENTER`/`+`/`-` buttons, and viewport culling for smooth rendering of 649 nodes.
- **Tests:** `mvn -o test` -> **15/15 passing** (`PassiveTreeGraphTest`: 2/2 validating >= 600 reachable nodes, outer Keystone pathing, ModifierEngine integration & respec).
- **Manual Validation Needed:** Visual inspection of zoom/pan feel, node readability, and label spacing across outer clusters in-game.

## Delivery 5 — Atomic Character Persistence (SP & LAN-Ready), Monster Rarities & Multi-Area Progression
- **Implemented:**
  - Added data-driven `src/main/resources/data/areas.yml` (4 progressive areas from Act 1 Monster Level 1 to Endgame Level 64) and `data/monster_mods.yml` (7 Magic/Rare monster modifiers).
  - Created `MonsterRarity` (`NORMAL`, `MAGIC`, `RARE`, `UNIQUE_BOSS`), `AreaDefinition`, `MonsterModDefinition`, `CharacterClass` (`MARAUDER`), and `ProgressionService` (scales enemy life/damage/speed/XP & loot quantity/ilvl across area level, monster rarity, and configurable LAN party size `jpoe.network.max-players: 4`).
  - Created `CharacterSaveService` implementing atomic YAML save/load (`./saves/<id>.yml` via temp-file + `ATOMIC_MOVE`) preserving full character build, 649-node passives, active flat-reservation auras, hotbar bindings, all 10 equipment slots (with original base affix rolls, natural implicits, corruption implicits, sockets, links, and nested gems), 10x5 matrix inventory grid coordinates, and anti-duplication item UUID validation.
  - Updated `Enemy` and `PoeHudRenderer.renderTargetBar` to color Magic/Rare targets and display rolled monster modifiers.
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **17/17 passing** (`JpoeServicesTest`: 3, `ModifierEngineTest`: 4, `EquipmentAndCraftingTest`: 4, `SkillTagsAndAuraTest`: 2, `PassiveTreeGraphTest`: 2, `PersistenceAndProgressionTest`: 2), repackaged executable JAR cleanly.
- **Manual Validation Needed:** Interactive UI integration for Character Select/Load screen on `TitleScreen` and spawning Magic/Rare variants live in `TwilightStrand3DScreen` (core services & HUD display are ready; UI selector screen queued as next immediate task).

## Polish & Content Update — PoE Paper-Doll Proportions + 60 Accessory Arts + 30 Curated Unique Accessories
- **Implemented:**
  - Redesigned `InventoryOverlay` paper-doll layout to mirror authentic symmetrical Path of Exile slot proportions (`u = 34px`): `MAIN_HAND` (`2x4`), `OFF_HAND` (`2x4`), `HELMET` (`2x2`), `BODY_ARMOUR` (`2x3`), `BELT` (`2x1`), `GLOVES` (`2x2`), `BOOTS` (`2x2`), `RING_LEFT` (`1x1`), `AMULET` (`1x1`), `RING_RIGHT` (`1x1`), plus a compact horizontal Active Links & Character Summary bar directly below the paper-doll.
  - Sliced all 60 accessory arts from `models/accessories/` into clean transparent PNGs under `src/main/resources/assets/textures/icons/accessories/` (10 Normal Rings, 10 Unique Rings, 10 Normal Amulets, 10 Unique Amulets, 10 Normal Belts, 10 Unique Belts) and wired dynamic icon auto-loading in `GameAssets.resolveDynamicIcon`.
  - Expanded `src/main/resources/data/item_bases.yml` to 55 bases (30 Normal Accessory bases mapped to the new art) and created `src/main/resources/data/unique_items.yml` + `UniqueItemDefinition` cataloging 30 curated Unique Accessories with fixed, build-defining attributes, loaded by `ItemDataRegistry`, instantiated by `CraftingService.createUnique`, and integrated into `LootService` drops (including guaranteed Unique Accessory drop from Hillock).
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **18/18 passing** (including `allThirtyUniqueAccessoriesAndThirtyNormalAccessoryBasesLoadAndEvaluate` in `EquipmentAndCraftingTest`).
- **Manual Validation Needed:** Visual inspection of the redesigned symmetrical PoE paper-doll layout and new accessory icons in-game.

## UI Enhancement — Larger Responsive Inventory Window & Authentic 12x5 (60-Slot) Path of Exile Grid
- **Implemented:**
  - Expanded `InventoryGrid` from `10x5` (50 slots) to authentic Path of Exile **`12x5` (60 slots)**.
  - Upgraded `InventoryOverlay` with responsive window scaling (`cellSize` 44–56px, Paper-Doll unit `u` 37–47px, panel width ~636px at 1440x860 up to ~712px at 1920x1080) and proportionally scaled sockets and Active Links bar.

## Delivery 6 — Full 3D Dual Wield & Off-Hand Visuals + Dual-Wield Combat Mechanics
- **Implemented:**
  - Upgraded `EntityActor3D` to detect BOTH `rightHandBone` (`mixamorig:RightHand`) and `leftHandBone` (`mixamorig:LeftHand`), adding `attachWeaponToLeftHand` (mirrored left-palm grip) and `attachShieldToLeftHand`.
  - Added 6 dedicated PBR 3D weapon & off-hand models in `ModelRegistry3D` (`weapon_greatsword`, `weapon_dagger`, `weapon_wand`, `weapon_staff`, `weapon_bow`, `weapon_shield`) alongside `weapon_club`, `weapon_axe`, `weapon_cleaver`, and `weapon_sword`.
  - Updated `TwilightStrand3DScreen.syncEquippedWeapon3D` to render BOTH Main-Hand and Off-Hand weapons/shields simultaneously across all 16 gear categories and fixed a constructor initialization NPE on `areaService` / `progressionService` (as well as in `TwilightStrandScreen` / `AreaService` / `JpoeGame`).
  - Implemented authentic Path of Exile Dual-Wield combat rules in `Player` & `CombatService`: live alternating Main/Off-Hand damage rolls for single-weapon attacks (`Heavy Strike`, `Basic Attack`, `Leap Slam`, `Ground Slam`), simultaneous 60% Main + 60% Off-Hand (= 120% combined weapon base damage) strikes for `Cleave`, plus `+10% MORE Attack Speed` and `+15% Block Chance`.
- **Tests:** `mvn -o test` -> **19/19 passing** (new `dualWieldCombatMechanicsAndHandAlternation` test in `EquipmentAndCraftingTest`).
- **Manual Validation Needed:** Visual verification in 3D mode equipping two 1H Swords/Axes/Daggers (both hands holding weapons) and 1H + Shield.

## Delivery 7 — Side-by-Side Equipment Comparison Tooltips & Live Flat-Mana Aura Toggle Panel
- **Implemented:**
  - Added side-by-side Equipped Gear Comparison Tooltips in `InventoryOverlay` whenever hovering an equippable item in the 12x5 inventory grid, complete with green/red stat deltas (`Avg Dmg`, `Arm`, `ES`) and a `CURRENTLY EQUIPPED` panel.
  - Added `OFFENCE & DEFENCE` / `AURAS` switcher tabs to `CharacterSheetOverlay` with interactive cards for all 8 flat-mana-reservation Auras (`data/auras.yml`), showing unreserved/reserved mana, Aura Effect multiplier, combat stance (`[DUAL WIELD]`, `[SHIELD]`, `[2H]`), and live activation/deactivation.
- **Tests:** `mvn -o test` -> **19/19 passing**.
- **Manual Validation Needed:** Visual inspection of side-by-side tooltips in `[I]` and live Aura toggling in `[C]`.

## Delivery 8 — Character Selection, Creation & Live Save/Load Persistence Flow
- **Implemented:**
  - Upgraded `TitleScreen` into a dark-fantasy Character Roster & Creation screen powered by `CharacterSaveService`, allowing players to view saved Marauder characters, type a custom name to create a new Marauder, continue an existing Exile with full gear/inventory/passives/auras intact, or delete saved Exiles.
  - Wired `CharacterSaveService` into `JpoeGame` (`startNewCharacter3D`, `loadAndStartCharacter3D`, `saveActiveCharacter`) and `TwilightStrand3DScreen` (restoring loaded characters cleanly, auto-saving on creation, level-up, and returning to Title, plus `[F5]` Quick-Save with banner feedback and starter `Corruption Stone` in the 12x5 inventory).
- **Tests:** `mvn -o test` -> **19/19 passing**.
- **Manual Validation Needed:** Visual verification of Character Creation / Continue / Delete flow on `TitleScreen` and `[F5]` Quick-Save banner in-game.

## Delivery 9 — Live Magic/Rare Elites, Area-Scaled Loot & Interactive Area Waypoint Progression (`[M]`)
- **Implemented:**
  - Created `AreaWaypointOverlay` (`[M]` key) displaying all 4 data-driven areas from `data/areas.yml` (*The Twilight Strand Lv 1*, *The Stormy Coast Lv 18*, *Caverns of Wrath Lv 46*, *Cathedral Sanctum Lv 64*) with Monster Level, Boss name, ilvl affix capacity hints (`2P/2S`, `3P/3S`, `4P/4S`), unlock status, and seamless travel carrying over the player's entire character build.
  - Wired `ProgressionService.rollMonsterRarity` and `scaleEnemy` live into `TwilightStrand3DScreen.spawnEnemy`, adding glowing 3D aura rings beneath Magic (blue) and Rare (gold) elites, unlocking the next area automatically on Boss kill, and dropping area-level/rarity-scaled items (`LootService.rollScaledMonsterLoot`) including Corruption Stones, higher-ilvl bases, and Unique Accessories.
- **Tests:** `mvn -o test` -> **19/19 passing**.
- **Manual Validation Needed:** Visual verification of glowing Magic/Rare aura rings, scaled loot drops, and `[M]` Waypoint area travel in-game.

## Delivery 10 — Authoritative Offline Single-Player & LAN Co-op Engine (`com.jpoe.network`)
- **Implemented:**
  - Built `com.jpoe.network.*` (`SessionMode`, `LootAllocationMode`, `PlayerSnapshot`, `GameSessionServer`, `LanHostServer`) with zero cloud/auth dependencies and zero graphical payload transmission.
  - Supports configurable max party size (`jpoe.network.max-players: 4`), join/disconnect/reconnect with atomic character persistence, proximity Aura sharing scaled by `AURA_AREA` & `AURA_EFFECT`, authoritative loot allocation (`FREE_FOR_ALL`, `SHORT_ALLOCATION`, `PERMANENT_ALLOCATION`) with anti-duplication claim lock, atomic player-to-player item trades with full inventory rollback, LAN discovery beacon encoding/parsing, and live TCP `PING`/`SNAPSHOT` host server.
  - Added `LanSessionAndMultiplayerTest` (2 comprehensive integration tests covering 4-player cap, proximity auras, loot allocation, disconnect persistence, atomic trade, LAN beacons, and real localhost TCP socket snapshot exchange).
  - Updated `ROADMAP.md` and `DECISIONS.md` (ADR-007 & ADR-008).
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **21/21 passing** across 7 test suites, repackaged executable JAR cleanly.
- **Manual Validation Needed:** Visual verification of all new in-game UIs (Dual Wield 3D models, side-by-side tooltips, Auras tab, Character Roster on TitleScreen, Magic/Rare elites & `[M]` Waypoint); future UI work queued for interactive LAN Host/Join lobby browser.

## Content & Socket Rules Update — 30 New Boots, Gloves & Helmets + Confirmed 4/6 Socket Caps & 6-Socket UI
- **Implemented:**
  - Sliced all 30 new armour pieces from `models/boots/boots.jpeg`, `models/gloves/gloves.jpeg`, and `models/helmets/helmets.jpeg` into crisp transparent PNGs under `src/main/resources/assets/textures/icons/armour/` and wired `assets/textures/icons/armour/` into `GameAssets.resolveDynamicIcon`.
  - Registered all **30 armour bases** (10 Helmets, 10 Gloves, 10 Boots covering Armour, Evasion, Energy Shield, Armour/Evasion, and Evasion/Energy Shield) in `src/main/resources/data/item_bases.yml` with `maxSockets: 4`, and set all `BODY_ARMOUR` bases to `maxSockets: 6`.
  - Fixed `CraftingService.applyJewellersOrb` and `rollInitialSockets` so Helmets/Gloves/Boots genuinely roll up to **4 sockets** and Body Armours roll up to **6 sockets**, and upgraded `InventoryOverlay.computeSocketRects` to render authentic Path of Exile 5-socket and 6-socket zig-zag layouts.
  - Integrated Helmet, Gloves, Boots, and Jeweller's Orb drops across normal mobs, Shipwreck Cache, and Hillock in `LootService`.
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **22/22 passing** (new `helmetGlovesBootsMaxFourSocketsAndBodyArmourMaxSixSockets` test in `EquipmentAndCraftingTest`).

## QoL & Art Polish — Currency Orb Stacking (Up to 999) + Wide Full-Slot Normal Belt Art
- **Implemented:**
  - Added full stackable currency support (`Item.CURRENCY_MAX_STACK = 999`, `stackCount`, `maxStackSize`, `canStackWith`, `splitStack`) across `Item`, `LootService`, `InventoryGrid` (`autoAdd` auto-stacking with 999 overflow + `placeOrSwap` manual stack merge), and `CharacterSaveService` (persisting stack counts across save/load).
  - Upgraded `InventoryOverlay` with PoE-style top-left stack count badges (`1..999`), single-unit decrement on crafting (hold `SHIFT` to repeat-craft while orbs remain!), `Ctrl + Left-Click` half-stack splitting, and `Stack X / 999` tooltip readout.
  - Re-sliced all 10 normal belt icons (`belt_*.png`) to `200x96` wide edge-to-edge proportions so belts fill the `2x1` slot cleanly instead of looking small/ring-like.
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **23/23 passing** (new `currencyOrbsStackUpTo999SplitMergeAndOverflowCleanly` test in `EquipmentAndCraftingTest`).

## Major Architectural Reformulation — Skill Codex (`[K]`) with Focus Budget + Essence Stones & Link Resonances
- **Implemented:**
  - Authored `DESIGN_STUDY_SKILLS_AND_SOCKETS.md` comparing Path of Exile, Torchlight: Infinite, Diablo II/III/IV, and Last Epoch, and consolidated ADR-009 in `DECISIONS.md` and Phase 6 in `ROADMAP.md`.
  - **Skill Codex (`[K]`) & Progressive Focus Budget (`8c9c84e`):**
    - Added `StatType.FOCUS`, `data/focus_rules.yml` (base character Focus `25 + 1/level`, progressive slot costs `[0, 10, 25, 45, 70]`, deterministic character-level unlocks for all 9 active skills and 14 supports — all provisional & YAML-configurable).
    - Created `SkillCodex` (6 active skill slots × up to 5 tag-compatible supports, deterministic `evaluateFocus` preserving configuration while flagging excess supports inactive if Focus drops on gear swap) and `[K]` `SkillCodexOverlay` (Focus budget bar, active slots, support configuration, tag-filtered support picker, and deterministic Unlock/Acquire Trainer tab).
    - Added 4 behavioral supports (`Concentrated Effect`, `Pierce`, `Chain`, `Pyre Conversion`) to `SupportGemType` and `data/supports.yml` (now 14 total supports).
  - **Essence Stones & Link Resonances (`5f9b391`):**
    - Added `ItemType.ESSENCE_STONE`, `EssenceStoneDefinition`, `SocketResonanceDefinition`, `SocketSystemRegistry`, `data/essence_stones.yml` (12 contextual R/G/B Essence Stones granting distinct Weapon vs Armour vs Shield effects), and `data/socket_resonances.yml` (16 Link Resonances across 2L, 3L, 4L, and 6L including **Blood Pact** `R-R-R-B`, **Arcane Guardian** `B-B-B-R`, **Phantom Hunter** `G-G-G-B`, and **Sovereign Chorus** `B-B-R-G`).
    - Integrated Essence Stones and Link Resonances directly into `ItemModifierEvaluator` -> `ModifierEngine`, wired `BLOOD_MAGIC` skill life-spending into `Player`, and upgraded `InventoryOverlay` tooltips + the Active Resonances & Focus showcase bar.
  - **Gear Focus Progression, Essence Stone Drops & Save Persistence (`27067cf`):**
    - Added `baseFocus` across all 78 item bases (`ItemBaseDefinition`, `ItemDataRegistry`, `CraftingService`, `item_bases.yml`), plus `suffix_focus` in `data/affixes.yml` and `corrupt_focus` in `data/corruption_implicits.yml`.
    - Replaced physical Skill/Support gem drops in `LootService` and starter inventories (`TwilightStrand3DScreen`, `TwilightStrandScreen`) with Essence Stones (`crimson_ruby`, `verdant_emerald`, `azure_sapphire`, guaranteed `volcanic_ember` on first zombie).
    - Upgraded `CharacterSaveService` (`schemaVersion: 2`, backward-compatible with v1) to persist & restore `SkillCodex`, `baseFocus`, and `essenceStoneId` on items/sockets.
  - **Automated Verification:** Added `SkillCodexAndResonanceTest` (5 integration tests covering gear Focus scaling + graceful over-budget deactivation, behavioral tag supports, contextual Weapon/Armour/Shield Essence Stones, Blood Pact / Arcane Guardian / Phantom Hunter / dual-group Link Resonances, and full save/load + LAN session compatibility).
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **28/28 passing** across 8 test suites, executable JAR repackaged cleanly.
- **Manual Validation Needed:** Visual verification in-game of `[K]` `SkillCodexOverlay` layout & Focus over-budget indicator, Essence Stone tooltips & Link Resonance activation banners in `[I]`, and live combat feel of Blood Pact / Arcane Guardian / behavioral supports.

## UI & LAN Entry Screens — "J-Path Of Ednaldo" Logo, Character Creation Screen & Interactive LAN Multiplayer Lobby
- **Implemented:**
  - Generated custom dark-fantasy artwork under `src/main/resources/assets/textures/ui/`: transparent metallic-gold crest `title_logo_jpoe.png` (**J-PATH OF EDNALDO**), gothic dungeon hall backdrop `bg_lan_lobby.jpg`, and stormy coastal beach backdrop `bg_char_creation.jpg`, wired into `GameAssets`.
  - Upgraded `LanHostServer` with UDP LAN Beacon broadcaster (`startUdpBeacon`), room `INFO`, and live room `CHAT`/`CHATLOG` commands, and added `LanDiscoveryClient` for automatic UDP room discovery + real TCP `probeDirectIp` ping measurement.
  - Redesigned `TitleScreen` into the 3-column Character Creation & Selection screen (Classes Disponíveis with Marauder active + upcoming classes, central Marauder stage & local Exiles roster, Local & LAN mode checkboxes Standard/Hardcore/SSF/Trades/Privacy, and Solo 3D / Lobby LAN entry).
  - Created `LanLobbyScreen` (3-column LAN Multiplayer Lobby: live LAN Chat, UDP discovered rooms table, Room Details & Loot Mode toggle, Host Room / Join Room / Direct IP modal, and top-right Active Player card) wired cleanly into `JpoeGame` and `TwilightStrand3DScreen`.
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **28/28 passing** (including extended `LanSessionAndMultiplayerTest` validating TCP `INFO`, `CHAT`, `CHATLOG`, and `LanDiscoveryClient.probeDirectIp`).
- **Manual Validation Needed:** Visual inspection of both new entry screens, the J-Path Of Ednaldo crest, Host/Direct-IP LAN modal, and live LAN chat in-game.

## Playable Classes Expansion — Pedreiro (STR), Secreto (DEX) & Macumbeira (INT) + 3-Origin Passive Tree + Mixamo Animation Recycling
- **Implemented:**
  - Renamed Marauder to **Pedreiro** (`CharacterClass.PEDREIRO`, with backward-compatible `CharacterClass.fromSaveName("MARAUDER")`) and added **Secreto** (`CharacterClass.SECRETO`, Dexterity Assassin) and **Macumbeira** (`CharacterClass.MACUMBEIRA`, Intelligence Mage) with distinct base attributes, per-level scaling, starter weapons (`Adaga do Secreto`, `Varinha do Terreiro`, `Driftwood Club`), and class-tailored `SkillCodex` + hotbar presets.
  - Refactored `data/passive_tree.yml` & `PassiveTreeService` to **663 total nodes (660 allocatable)** across 54 clusters with 3 validated `START` origins (`marauder_start` = *Origem do Pedreiro*, `secreto_start` = *Origem do Secreto* in SW Dexterity sector, `macumbeira_start` = *Origem da Macumbeira* in NW Intelligence sector), plus automatic class-origin camera centering and color-coded start emblems in `PassiveTreeOverlay`.
  - Loaded `models/secreto.glb` and `models/macumbeira.glb` in `ModelRegistry3D`, implemented automatic Mixamo skeletal animation recycling (`tryRecycleMixamoAnimations`) from `marauder.glb` onto any Mixamo-rigged character `.glb` with 0 clips, and added procedural locomotion/attack motion + fallback hand weapon attachment in `EntityActor3D` so unrigged meshes are already playable immediately.
  - Updated `TitleScreen` (all 3 classes selectable and playable), `CharacterSheetOverlay`, `JpoeGame`, `TwilightStrand3DScreen`, and added `pedreiroSecretoAndMacumbeiraHaveDistinctClassOriginsAttributesAndTreePaths` in `PassiveTreeGraphTest`.
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **29/29 passing**.
- **Manual Validation Needed:** Visual verification in-game of Pedreiro, Secreto, and Macumbeira 3D models, `[P]` Passive Tree auto-centering on each class's start origin, and optional Mixamo Auto-Rig pass on `secreto.fbx`/`macumbeira.fbx` to unlock full skeletal animations automatically.

## 3D Pipeline Cleanup & Blender 5.3 Baking — Rigged Secreto & Macumbeira GLBs + 6 Base 3D Weapons + Clean `models/` Layout
- **Implemented:**
  - Baked `models/characters/secreto.glb` (2.0 MB, 36 Mixamo bones, 9 animations: `Idle`, `Run`, `Attack`, `Attack2`, `Cleave`, `GroundSlam`, `Jump`, `Hit`, `Death`) and `models/characters/macumbeira.glb` (2.4 MB, 45 Mixamo bones, 10 magic animations: `Idle`, `Idle2`, `Run`, `Walk`, `Attack`, `Cleave`, `GroundSlam`, `Jump`, `Hit`, `Death`) using Blender 5.3 headless NLA export.
  - Converted all 6 `base_weapons/*.fbx` (`axe`, `club`, `dagger`, `sword`, `wand`, `shield`) into normalized grip-pivoted `.glb` assets under `models/weapons/weapon_*.glb`.
  - Refactored `models/` into clean runtime-only directories (`models/characters/`, `models/enemies/`, `models/weapons/`), renaming `marauder.glb` -> `pedreiro.glb` and removing ~200 MB of redundant raw `.fbx`, duplicate `.glb`, and already-processed 2D sheet images.
  - Updated `ModelRegistry3D.findExternalModel` (subfolders + weapon grip pivot preservation), `CharacterClass.PEDREIRO` (`modelKey = "pedreiro"`), and `models/README.txt`.
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **29/29 passing**.
- **Manual Validation Needed:** Visual inspection in-game of Secreto's Sword & Shield animations, Macumbeira's 1H/2H Magic animations, and hand grip orientation of the 6 newly converted 3D weapon `.glb` models.

## Procedural Equipment Expansion — 32 New PoE-Style Wands, Shields, Clubs & Daggers + Thematic Rare Naming
- **Implemented:**
  - Sliced and tightly trimmed all **32 new weapon & shield icons** from the 4 uploaded sheets into `src/main/resources/assets/textures/icons/weapons/` (`10 Wands`, `10 Shields`, `6 Clubs`, `6 Daggers`) and wired `assets/textures/icons/weapons/` into `GameAssets.resolveDynamicIcon`.
  - Registered all **32 progressive bases** (Lv 1–66) in `src/main/resources/data/item_bases.yml` (totaling **105 data-driven bases**), with category-authentic base stats and natural implicits (Spell Damage/Cast Speed on Wands, Block/Armour/Evasion/ES/Res/Life on Shields, Physical/Melee/AoE on Clubs, High Crit Chance/Multi on Daggers).
  - Upgraded `CraftingService` with **category-specific Rare naming** (distinct suffix pools for Wands, Daggers, Maces, Shields, Swords, Axes, Armour, Rings, Amulets, Belts) and attribute-weighted initial socket color rolling (`STR -> R`, `DEX -> G`, `INT -> B`).
  - Integrated procedural Normal/Magic/Rare drops of all 32 new bases into `LootService` (normal mobs, Shipwreck Cache, Hillock, scaled elites) and updated starter weapons for Pedreiro, Secreto, and Macumbeira to showcase the new art.
  - Added `thirtyTwoNewWandsShieldsClubsAndDaggersLoadWithIconsAndProceduralRarities` in `EquipmentAndCraftingTest`.
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **30/30 passing**.


### 2026-12-09 — Fix Secreto/Macumbeira 3D Root Motion Teleport, Clip Windows & Untextured Material Fallback
- **Root-Motion In-Place Lock (`secreto.glb` & `macumbeira.glb` + `ModelRegistry3D.java`):**
  - Stripped horizontal `mixamorig:Hips` translation drift (`3.0m–4.2m` forward per loop in `Run`, `Walk`, `Attack`, `Attack2`, `Cleave`, `Death`) from `models/characters/secreto.glb` and `models/characters/macumbeira.glb`, locking horizontal drift to `0.0000 cm` while preserving vertical `Z` bounce, jump arcs, and death fall.
  - Added defensive runtime `stripHorizontalRootMotion(...)` in `ModelRegistry3D.java` so future Mixamo exports without "In Place" checked never cause loop teleports.
- **Animation Playback Fixes (`EntityActor3D.java`):**
  - Fixed player locomotion so players (`bossPhase == 0`) always prefer `Run` instead of `Walk` (fixing Macumbeira slow-walking).
  - Added safe `playClipWindow(...)` clamping against each clip's actual `Animation.duration` (fixing Secreto's `1.00s` `GroundSlam` and `1.33s` `Attack2`), and defaulted Secreto's primary attack to the grounded `Attack2` slash.
- **External Texture Auto-Binding & Dark-Fantasy PBR Fallback (`ModelRegistry3D.java`):**
  - Identified that Mixamo's `.fbx` exports stripped embedded textures from `secreto.glb` and `macumbeira.glb` (while keeping `TEXCOORD_0` UVs intact).
  - Added `applyExternalTextureOrPbrFallback(...)` to automatically bind companion `models/characters/<key>.png`/`.jpg` textures if dropped in, and apply rich dark-fantasy PBR fallback finishes for untextured characters and 3D weapons instead of flat white.
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **30/30 passing**.


### 2026-12-09 — 21 JSON-Driven Skills (STR / DEX / INT), Ornate Icons, Class Defaults & Cross-Class Codex
- **21 Individual Skill JSON Configs (`src/main/resources/data/skills/*.json` + `index.json`):**
  - Migrated active skill definitions to per-skill JSON files containing `title`, `subtitle`, `description`, `icon`, `gemColor`, `preferredClass`, `starterForPreferredClass`, `unlockLevel`, `npcPrice`, `tags`, and full `behavior` parameters (`manaCost`, `baseCooldown`, `damageMultiplier`, `range`, `baseRadius`, `arcDegrees`, `knockback`, `hitCount`, `baseProjectiles`, `projectileSpeed`, `piercing`, `bounces`, `dashDistance`, `stunDuration`, `chillDuration`, `poisonDuration`, `critBonusChance`, `physToChaosConversion`, `randomElementalConversion`, `spellBaseDamageMin/Max`, `spellDamageType`) so any buff/nerf/rebalance can be applied directly in JSON without recompiling Java.
- **21 Ornate Framed Skill Icons (`src/main/resources/assets/textures/icons/skills/`):**
  - Sliced all 21 framed icons from the Strength (Red), Dexterity (Green), and Intelligence (Blue) sheets and wired dynamic icon loading in `GameAssets.getSkillIcon(...)`.
- **12 Brand-New Skills Implemented in 3D Combat & CombatService:**
  - **Força / Pedreiro (7 total):** Heavy Strike, Cleave, **Charge** (path-crushing dash + stun), Ground Slam, Leap Slam, **Sweep** (360° knockback spin), **Boneshatter** (crushing hit + AoE crater shockwave).
  - **Destreza / Secreto (7 total):** Dash, **Double Strike** (dual rapid strikes + crit bonus), **Reave** (wide emerald cleave arc), **Poison Strike** (60% Phys->Chaos + corrosive acid pool), **Wild Strike** (random Fire/Cold/Lightning conversion + elemental proc), **Flicker Strike** (instant teleport rift strike + crit), **Cyclone** (advancing 3-pulse 360° spin).
  - **Inteligência / Macumbeira (7 total):** Fire Bolt, Frost Bolt, Sparks, **Ice Nova** (360° Cold crystal burst + Chill), **Shock Nova** (360° Lightning ring with outer-ring bonus), Chain Lightning, **Chaos Bolt** (piercing pure Chaos orb).
- **Class Inclinations with Cross-Class Freedom (`SkillCodex`, `Player`, `SkillCodexOverlay`):**
  - Pedreiro starts with Heavy Strike / Cleave / Charge; Secreto starts with Double Strike / Reave / Dash; Macumbeira starts with Fire Bolt / Frost Bolt / Sparks.
  - Upgraded the `[K]` Skill Codex Trainer tab into 3 attribute columns (Força / Destreza / Inteligência) with icons & hover descriptions, allowing ANY class to acquire ANY of the 21 skills.
- **Tests:** Added `twentyOneJsonSkillsLoadWithClassDefaultsIconsAndCrossClassFreedom` in `SkillCodexAndResonanceTest`; `mvn -o package` -> **BUILD SUCCESS**, **31/31 passing**.


### 2026-12-09 — 3D Shield Alignment Fix, PoE Character Sheet [C], Class Portraits, Passive Medallions & Live 3D Idle Selection
- **3D Shield Alignment & Scale (`EntityActor3D.java` + `ModelRegistry3D.java`):**
  - Attached 3D shields vertically to `mixamorig:LeftForeArm` with outward offset (`+0.14m` along `+Z`) and removed the erroneous `-90° Y` rotation that flipped the shield horizontally around the torso; normalized shield diameter from `1.12m` to a realistic `0.72m`.
- **Ornate Class Portraits & Attribute Medallions (`GameAssets.java` + `icons/classes/` + `icons/passives/`):**
  - Sliced `class_pedreiro.png`, `class_secreto.png`, and `class_macumbeira.png` (256x256 ornate frames) and `node_str.png`, `node_dex.png`, and `node_int.png` (128x128 transparent circular medallions).
  - Rendered STR/DEX/INT medallions directly on attribute nodes in `PassiveTreeOverlay.java` and class portraits on the 3 `START` origin nodes, `TitleScreen`, `LanLobbyScreen`, and `CharacterSheetOverlay`.
- **Authentic Path of Exile Character Sheet (`CharacterSheetOverlay.java` + `TwilightStrand3DScreen.java`):**
  - Redesigned `[C]` with Class Portrait + Level medallion + Life/Mana/ES/Focus summary + glowing STR/DEX/INT attribute triad + clickable horizontal Active Skill icon strip + 4 tabs (`Offence`, `Defence`, `Misc`, `Auras`) with zebra-striped scrollable rows (mouse wheel + scrollbar) and right-aligned stat values.
- **Live 3D Animated Idle Showcase (`TitleScreen.java` + `ModelRegistry3D.loadCharacterShowcaseOnly()`):**
  - Replaced the static 2D sprite on the Character Selection/Creation screen with a live PBR 3D `SceneManager` rendering the selected class (`Pedreiro`, `Secreto`, or `Macumbeira`) holding its starter weapon and playing its real `Idle` animation, with click-drag 360° rotation.
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **31/31 passing**.


### 2026-12-09 — Restore Original Hunyuan3D Textures on Rigged Secreto & Macumbeira + Lower 3D Showcase Framing
- **Texture Restoration (`models/characters/secreto.glb`, `models/characters/macumbeira.glb`):**
  - Injected original 2.5MB embedded PNG albedo textures from backup Hunyuan3D `.glb`s directly into the Mixamo-rigged, zero-root-motion `secreto.glb` and `macumbeira.glb` (identical mesh UV maps `tmp85eaj435.ply` & `tmpswfe0gyx.ply`).
- **3D Showcase Framing (`TitleScreen.java`):**
  - Lowered the 3D Idle preview character onto the dark beach sand (`translateY = -0.22f`, camera `y = 1.15f -> 0.88f`) and raised the character nameplate cleanly above the head.
- **Tests:** 31/31 passing (JAR repackage locked while user's game window is open — close game window & run `mvn -o package` to refresh `TitleScreen` position).


### 2026-12-09 — Act 1 Town (Vila do Ednaldo), 3D Animated NPCs & Stash, Gold Economy, 7 Currency Icons & Torchlight-Style Skill Codex
- **3D Textured Animated NPCs & Stash (`models/npcs/` + `models/props/` + `ModelRegistry3D.java`):**
  - Baked `npc_jose.glb` (**José — Ferreiro**), `npc_amanda.glb` (**Amanda — Vendedora Mística**), and `npc_cleide.glb` (**Cleide — Sábia das Habilidades**) via Blender 5.3 from Mixamo rigged FBX + textured GLB pairs (with horizontal root motion locked at `0.00cm`), plus normalized `stash.glb` (**Baú Pessoal**) grounded at `Y=0`.
- **Act 1 Safe Zone (`Vila do Ednaldo`) & Progression (`areas.yml`, `AreaDefinition`, `ProgressionService`, `TwilightStrand3DScreen`, `AreaWaypointOverlay`):**
  - Added `act1_town` (`safeZone: true`, `nextAreaId: the_coast`) reached through the Iron Gate after defeating Hillock on *The Twilight Strand*, via `[M]` Waypoint, or via `[T]` quick Town Portal / `Scroll of Portal`.
  - Entering Town disables offensive combat, refills Life/Mana/ES/Flasks to 100%, renders the 3 animated NPCs, 3D Stash, and Blue Waypoint with floating nameplates and walk-to-interact.
- **Town Vendors, Persistent Stash & Gold Economy (`TownVendorOverlay`, `StashOverlay`, `Player`, `CharacterSaveService`, `LootService`):**
  - Added Gold currency (starter `80g`, dropped by all defeated enemies, persisted in `saves/*.yml`) and persistent `12x8` personal Stash grid (`StashOverlay`) synced side-by-side with `[I]` Inventory.
  - Built `TownVendorOverlay` for **José** (rolling gear stock + 15g stock refresh + Buy/Sell) and **Amanda** (Currency Orbs, `Scroll of Portal`, `Corruption Stone`, Essence Stones + Buy/Sell), and wired **Cleide** to open the Skill Trainer tab with Gold pricing.
- **7 New Currency & Scroll Icons (`GameAssets.java` + `assets/textures/icons/`):**
  - Sliced and wired `icon_orb_chaos.png`, `icon_orb_alch.png`, `icon_orb_alt.png`, `icon_orb_divine.png`, `icon_scroll.png`, `icon_scroll_portal.png`, and `icon_orb_corruption.png`.
- **Torchlight: Infinite-Style Skill Codex & Enriched 21 Skill JSONs (`data/skills/*.json`, `SkillDefinition`, `EquipmentLoadout`, `SkillCodexOverlay`):**
  - Enriched all 21 skill JSONs with explicit `allowedWeapons`, `allowedWeaponsLabel`, 3 Portuguese `detailedEffects` bullets, and Gold `npcPrice` (`25g–145g`), enforced in `EquipmentLoadout.canUseSkill(...)`.
  - Redesigned `[K]` `SkillCodexOverlay` with left-side visual Active Skill Chains (56×56 icon + 5 connected support nodes + weapon compatibility alerts) and right-side full detail card (weapon rules, live DPS/Mana/CD/Crit/AoE, Portuguese effect bullets, Focus slots, and Cleide Gold shop).
- **Tests:** Added `act1TownSafeZoneSkillWeaponRulesGoldAndStashPersistCleanly` in `SkillCodexAndResonanceTest`; `mvn -o package` -> **BUILD SUCCESS**, **32/32 passing**.
- **Manual Validation Needed:** Visual verification in-game of *Vila do Ednaldo* layout (3D NPCs José/Amanda/Cleide + Stash scale & facing), `TownVendorOverlay`, `StashOverlay`, `[M]` Waypoint 5-area layout, and the redesigned Torchlight-style `[K]` Skill Codex.


### 2026-12-09 — PoE Skill Mechanics (Reave Stages, Trauma, Bleed/Poison, Flicker Reset), Upgraded 3D VFX, PoE Celestial Passive Tree, 4 New Orb Icons & 5 Distinct 3D Biome Maps
- **4 High-Res Currency Orb Icons (`GameAssets.java`, `LootService.java`, `assets/textures/icons/`):**
  - Sliced and wired `icon_orb_trans.png`, `icon_orb_chrom.png`, `icon_orb_fusing.png`, and dedicated `icon_orb_jeweller.png` (`orb_jeweller`).
- **PoE Signature Skill Mechanics, Tag-Driven Stats & Upgraded 3D VFX (`Player`, `Enemy`, `CombatService`, `ModelRegistry3D`, `TwilightStrand3DScreen`, `PoeHudRenderer`):**
  - **Hold-to-Attack/Channel** on `RMB, Q, W, E, R, SPACE`.
  - **Reave (4-Stage Expanding AoE):** stacks 1..4 stages (+25% MORE AoE/stage up to 200% reach), renders layered emerald crescent energy waves (`slashEmeraldModel` + `ringEmeraldModel`), displays `RVx` HUD buff badge, and resets when casting other offensive skills.
  - **Boneshatter (Trauma Stacks 1..10):** +10% MORE Damage per Trauma stack + Armour-mitigated Physical recoil + expanding seismic crater + `TRx` HUD buff badge.
  - **Double Strike (Bleed + +35% MORE vs Bleeding), Poison Strike (Stacking Chaos Poison DoT), Flicker Strike (Frenzy Cooldown Reset on Crit/Kill + emerald afterimage trail), Wild Strike (Fire Nova / 3 Fanned Cold Waves / 4-Jump Lightning Arc), Chaos Bolt (`chaosOrbModel` + `ringVioletModel`).**
  - Made `getSkillAttackSpeedMultiplier`, `getSkillCritChance`, and `getSkillCritMultiplier` pass `skill.getTags()` into `ModifierEngine`, and added color-coded `SkillTag` pill tooltips on the bottom HUD hotbar.
- **PoE-Faithful Celestial Passive Skill Tree (`PassiveTreeService`, `PassiveTreeOverlay`):**
  - Added multi-source BFS `findShortestPathFromAllocated(...)` for live cyan-gold shortest-path preview on hover and **One-Click Multi-Node Path Allocation**.
  - Added engraved concentric golden astrolabe rings, 3-sector STR/DEX/INT nebula glows, twinkling starfield, automatic Cluster Wheel orbital halos, octagonal Keystones & double-ring Notables, Left-Drag panning, quick sector jump buttons (`PED`, `SEC`, `MAC`), and a live **Keyword Search Bar** pulsing crimson-gold beacons on all matching nodes.
- **5 Distinct 3D Biome Maps (`ModelRegistry3D`, `TwilightStrand3DScreen`):**
  - Added 4 seamless procedural PBR ground textures & 9 architectural 3D prop models (`townHouse`, `townCampfire`, `townForge`, `townArcaneStand`, `townLectern`, `townPalisade`, `crystalCluster`, `cathedralColumn`, `cathedralCarpet`) with dynamic `rebuildBiomeEnvironment(areaId)`:
    - **`act1_town` (*Vila do Ednaldo*):** Medieval cobblestone plaza, timber houses, palisade courtyard, campfire, José's Forge, Amanda's Arcane Stand, Cleide's Lectern, warm golden dusk lighting, rising embers (zero beach/ocean/rain!).
    - **`twilight_strand`:** Stormy shipwreck beach, surf, rain & lightning.
    - **`the_coast`:** Mossy cliffstone crags, weathered stone ruins, storm-teal coastal mist.
    - **`caverns_of_wrath`:** Cracked obsidian basalt dungeon, 18 glowing cyan crystal clusters, violet-crimson fog & floating crystal dust.
    - **`cathedral_sanctum`:** Gothic checkered marble nave, royal crimson carpet runner, fluted marble columns, gold braziers & blood-moon fog.
- **Manual Validation Needed:** Visual inspection of all 5 3D biomes via `[M]` Waypoint / `[T]` Town Portal, Reave 4-Stage & Boneshatter Trauma combat feel, and the PoE Passive Tree `[P]` search & shortest-path allocation.


### 2026-12-10 — Autonomous ComfyUI + TRELLIS.2 PBR 3D Asset Pipeline + First 4 Real 3D Props for Vila do Ednaldo
- **ComfyUI + TRELLIS.2 Local API Bridge (`tools/trellis3d.py` + `tools/README_TRELLIS3D.md`):**
  - Integrated direct HTTP REST client to local ComfyUI (`http://127.0.0.1:8188`, RTX 3090 24GB, `ComfyUI-TRELLIS2` `1024_cascade` + `sageattention`/`flash_attn`), executing `LoadImage -> Trellis2RemoveBackground (low_vram=True) -> LoadTrellis2Models -> Trellis2GetConditioning -> Trellis2ImageToShape -> Trellis2ShapeToTexturedMesh -> Trellis2ProcessMesh -> Trellis2RasterizePBR -> Trellis2ExportTrimesh (.glb)` plus automatic Blender 5.3 centering/grounding (`Y=0`).
- **Lioneye's Watch-Inspired Vila do Ednaldo + 4 Generated TRELLIS.2 PBR `.glb` Props (`models/props/`):**
  - `town_shelter.glb` (`3.82 MB`, `22,755 tris`, 2 PBR maps, `4.20m`) — Salvaged shipwreck wooden encampment shelter canopy behind Amanda & Cleide.
  - `town_forge.glb` (`3.66 MB`, `15,072 tris`, 2 PBR maps, `2.35m`) — Stone blacksmith hearth, heavy iron anvil on oak stump & barrel beside José.
  - `town_noticeboard.glb` (`3.44 MB`, `19,531 tris`, 2 PBR maps, `2.40m`) — Weathered wooden noticeboard with parchment scrolls, lantern & cart wheel beside the northern exit arch.
  - `town_campfire.glb` (`3.60 MB`, `10,615 tris`, 2 PBR maps, `1.85m`) — Stone campfire pit with charred logs, glowing embers & iron cauldron tripod.
- **Manual Validation Needed:** Open the game, press `[T]` to visit **Vila do Ednaldo**, and inspect the 4 live TRELLIS.2 PBR models, their rotations/scales, and the Blue-Orange Lioneye's Watch lighting!


### 2026-12-10 — Coastal Stone Fortress Diorama Rebuild for Vila do Ednaldo (6 New Modular PBR Fortress .glb Assets + Direct Coast Exit Portal)
- **Modular Coastal Fortress PBR Kit (`models/props/`):**
  - Sculpted and exported 6 textured PBR `.glb` architectural assets matching the Lioneye's Watch diorama (`town_stone_arch.glb`, `town_palisade_wall.glb`, `town_ruined_wall.glb`, `town_waypoint_pad.glb`, `town_wood_bridge.glb`, `town_watchtower.glb`) alongside the 4 TRELLIS.2 hero props (`town_shelter`, `town_forge`, `town_noticeboard`, `town_campfire`).
- **Diorama-Accurate Vila do Ednaldo Layout (`ModelRegistry3D.java`, `TwilightStrand3DScreen.java`):**
  - Rebuilt `act1_town` as a coastal stone promontory overlooking the animated ocean (no storm rain) with circular stone Waypoint dais + timber pier bridges + entry archway at South, shipwreck shelter + campfire + Stash + Amanda & Cleide at North-West, Noticeboard + twin ruined arches + clickable **`A Costa (Costa Tempestuosa Lv 18)`** exit portal (`TownInteractKind.COAST_EXIT`) at North-Center, and a divided East Courtyard featuring José, his TRELLIS.2 Forge, and the 6.8m ruined Watchtower with spiral steps & draped sail!
  - Reused `town_stone_arch.glb` and `town_ruined_wall.glb` as weathered coastal ruins in `the_coast`.
- **Tests:** `mvn -o package` -> **BUILD SUCCESS**, **33/33 passing**.
- **Manual Validation Needed:** Visual inspection of the rebuilt Vila do Ednaldo coastal fortress (`[T]`) — checking arch clearances, Waypoint dais + bridges, Watchtower silhouette, and clicking the Northern twin-arch exit to `the_coast`.
