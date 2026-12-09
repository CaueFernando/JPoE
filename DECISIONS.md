# JPoE — Architectural Decision Records (ADR)

This document records significant architectural decisions so any developer or AI session can understand the rationale, constraints, and invariants of the JPoE codebase.

---

## ADR-001: Data Format & Zero-Dependency Data-Driven Loading
- **Status:** Accepted
- **Context:** JPoE uses Spring Boot 4.0.10 (headless) + LibGDX 1.14.2 on Java 25, running builds offline (`mvn -o package`) with no external network dependencies. `snakeyaml-2.5.jar` and LibGDX `JsonReader` are already bundled on the runtime classpath.
- **Decision:** Store game data definitions (item level brackets, item bases, affixes, corruption implicits, skills, supports, auras, passive tree graph, areas, monster mods) as human-readable YAML files under `src/main/resources/data/` parsed via `org.yaml.snakeyaml.Yaml`, and persist character saves as YAML/JSON locally under `./saves/`.
- **Consequences:** Designers can edit or extend game content without writing Java classes or adding Maven dependencies; every registry validates its data at startup/test time.

## ADR-002: Unified Modifier Engine (`FLAT`, `INCREASED`, `REDUCED`, `MORE`, `LESS`, `OVERRIDE`)
- **Status:** Accepted
- **Context:** Previously, bonuses from gear, passives, and support gems were manually summed across `Player.java` and `CombatService.java`. Adding Energy Shield, Evasion, Chaos, Auras, Damage Conversion, and 600+ passive nodes would cause exponential duplication and subtle bugs.
- **Decision:** Introduce `com.jpoe.engine.modifier.ModifierEngine` with a single deterministic evaluation formula:
  1. If any matching `OVERRIDE` modifier applies, return the override value (e.g., Blood Magic sets `MAX_MANA = 0`, Chaos Inoculation sets `MAX_LIFE = 1` & `CHAOS_RESISTANCE = 100`, Resolute Technique sets `CRIT_CHANCE = 0`).
  2. Otherwise: `effective = (base + sum(FLAT)) * max(0, 1 + sum(INCREASED) - sum(REDUCED)) * product(1 + MORE_i) * product(max(0, 1 - LESS_j))`.
  3. Conditional modifiers (`ModifierCondition`) and tag-scoped modifiers (`Set<SkillTag>`) are filtered by `ModifierContext` before aggregation.
  4. Damage conversion follows PoE order (`Physical -> Lightning -> Cold -> Fire -> Chaos`), proportionally normalizing conversions if outgoing total from a type exceeds 100%, while preserving original source tags for modifiers and applying `Gain X% as Extra Y` cleanly.
- **Consequences:** Equipment, passives, support gems, auras, buffs, and monster mods all emit the same `Modifier` primitive. Adding new stats or mechanics requires zero duplicated formulas.

## ADR-003: Tier-Free Affixes, Item Level Capacity, and Non-Recursive Affix Amplification
- **Status:** Accepted
- **Context:** JPoE distinguishes itself from classic PoE affix tiers: every affix has one canonical value range regardless of `itemLevel`, while `itemLevel` controls maximum explicit Prefix/Suffix slots (`1–44: 2/2`, `45–59: 3/3`, `60+: 4/4`). Special item bases (e.g., *Astral Plate*, *Celestial Ring*) amplify explicit prefixes or suffixes on that item.
- **Decision:**
  - Separate `itemLevel` (drop/crafting capacity) from `requiredLevel` (equip requirement).
  - Store rolled explicit modifiers as structured `RolledModifier` records keeping their immutable `baseValue` (and `baseMin`/`baseMax` for damage ranges).
  - Compute effective modifier values dynamically via `ItemModifierEvaluator` using the item's `PREFIX_MODIFIER_EFFECT` / `SUFFIX_MODIFIER_EFFECT` natural implicits.
  - Strictly forbid recursive amplification: amplification applies ONLY to eligible explicit Prefixes or Suffixes on the same item — never to itself, other amplification modifiers, natural implicits, or corruption implicits.
- **Consequences:** Tooltips can display exact effective values and reveal original base rolls on demand (`[ALT]` / detail view); crafting operations recalculate cleanly without drift or compounding bugs.

## ADR-004: Non-Destructive Corruption Stone
- **Status:** Accepted
- **Context:** Unlike PoE's Vaal Orb brick/lock mechanic, JPoE's `Corruption Stone` is an additional axis of item progression.
- **Decision:** Each equippable item has a dedicated `corruptionImplicit` slot separate from `naturalImplicit` and explicit prefixes/suffixes. Applying a `Corruption Stone` rolls from `data/corruption_implicits.yml`, replacing any prior `corruptionImplicit` (cap = 1). All other crafting orbs (Transmutation, Augmentation, Alchemy, Chaos, Divine, Exalted, Annulment, Chromatic, Fusing) remain usable and preserve `corruptionImplicit`.
- **Consequences:** Encourages experimentation and endgame crafting without permanent brick frustration.

## ADR-005: Flat Mana Reservation Auras & Levelless Tag-Based Gems
- **Status:** Accepted
- **Context:** Gems in JPoE do not gain XP or levels; character power scales via gear, attributes, passives, links, and auras. Auras must reserve a **flat** amount of mana (no percentage reservation, no reservation efficiency).
- **Decision:**
  - `SkillDefinition` carries `Set<SkillTag>`; `SupportDefinition` carries `requiredTags`, `excludedTags`, `manaMultiplier`, and `List<Modifier>`. Compatibility is purely tag-driven.
  - `AuraDefinition` carries `flatManaReservation` (e.g., `100`, `120`) and `List<Modifier>` scaled by `(1 + AURA_EFFECT)`.
  - `availableMana = max(0, maxMana - totalFlatManaReserved)`. Attempting to activate an aura whose flat cost exceeds remaining available mana fails cleanly; deactivating immediately releases the mana and removes modifiers.
- **Consequences:** Builds specializing in multiple auras scale `MAX_MANA`, `MANA_REGEN`, `AURA_EFFECT`, `AURA_AREA`, and `WITH_ACTIVE_AURA` conditional passives/gear.

## ADR-006: Shared Authoritative Client-Server Architecture for Offline Single-Player & LAN Co-op
- **Status:** Accepted
- **Context:** JPoE must run 100% offline in single-player while natively supporting cooperative LAN multiplayer (up to 4 players, configurable) without online authentication, cloud services, or duplicating gameplay rules between client and server.
- **Decision:**
  - All authoritative gameplay rules (`ModifierEngine`, `CombatService`, `EquipmentLoadout`, `ItemDataRegistry`, `CraftingService`, `SkillRegistry`, `AuraService`, `PassiveTreeService`, `CharacterSaveService`, monster/loot simulation) MUST remain strictly headless, deterministic, and per-player-scoped (`Player` / entity IDs, zero static global player state, zero LibGDX rendering calls).
  - Single-player and LAN Host share the exact same authoritative simulation engine; clients send compact intent commands and receive state deltas (movement, animation triggers, skill/projectile spawns, VFX cues, Life/Mana/ES, party auras) — never textures or `.glb` assets.
  - Aura modifiers are designed as transferable `AuraContribution` sets keyed by source player ID and `AURA_AREA` radius so nearby party members can receive shared auras cleanly without refactoring `ModifierEngine`.
  - Character persistence uses atomic save files with unique item UUIDs so the same character can move safely between Single-Player and LAN sessions without duplication on disconnect/reconnect.
- **Consequences:** All 5 foundational deliveries in this session are immediately LAN-ready by construction, enabling incremental migration to an embedded/LAN server layer in Phase 6 without refactoring core RPG systems.

## ADR-007: Dual-Wield Combat Mechanics & Dual-Hand 3D Bone Attachment
- **Status:** Accepted
- **Context:** Equipping two one-handed weapons previously applied loadout bonuses (+10% MORE Attack Speed, +15% Block Chance), but `EntityActor3D` only tracked `rightHandBone` and `CombatService` always averaged weapon damage without alternating swings or Cleave's simultaneous dual-strike behavior.
- **Decision:**
  - `EntityActor3D` detects both `rightHandBone` (`mixamorig:RightHand`) and `leftHandBone` (`mixamorig:LeftHand`), attaching Main-Hand weapons to the right palm and mirrored Off-Hand weapons or Shields (`attachShieldToLeftHand`) to the left hand across all 10 procedural/external 3D weapon & shield models.
  - `Player.getWeaponDamageRangeForSkill(skill, advanceHand)` implements authentic Path of Exile Dual Wield rules: single-weapon melee attacks (`Heavy Strike`, `Basic Attack`, `Leap Slam`, `Ground Slam`) alternate Main Hand ↔ Off-Hand on live swings while showing exact average DPS on the Character Sheet; `Cleave` strikes simultaneously with **60% Main + 60% Off-Hand** (= 120% combined weapon base damage).
- **Consequences:** Dual Wielding feels visually and mechanically distinct from 2H and 1H+Shield builds, with deterministic test coverage in `EquipmentAndCraftingTest`.

## ADR-008: Zero-Dependency Authoritative LAN Session Core (`com.jpoe.network`)
- **Status:** Accepted
- **Context:** JPoE must remain 100% offline-capable with zero cloud or auth dependencies while supporting cooperative LAN play (up to 4 players, configurable).
- **Decision:** Implement `GameSessionServer` + `LanHostServer` using only JDK standard networking (`java.net.ServerSocket`/`Socket`) and compact graphics-free `PlayerSnapshot` & UDP beacon strings (`JPOE_LAN_V1|...`). Centralize party membership caps, `LootAllocationMode`, proximity Aura sharing (`BASE_AURA_SHARE_RADIUS * auraAreaMultiplier`), atomic player-to-player item trades with full grid rollback, and atomic character saves on disconnect inside `GameSessionServer`.
- **Consequences:** Both embedded Single-Player and LAN Host reuse identical authoritative state rules with verified anti-duplication guarantees (`LanSessionAndMultiplayerTest`).

## ADR-009: Skill Codex (`[K]`) with Focus Budget & Equipment Essence Stones + Link Resonances
- **Status:** Accepted
- **Context:** Because JPoE skills and supports intentionally have no individual levels, XP, or quality, treating them as physical socketed gem items duplicated PoE friction without its gem-leveling reward and forced players to break gear upgrades just to preserve skill links (see `DESIGN_STUDY_SKILLS_AND_SOCKETS.md`).
- **Decision:**
  1. **Skill Codex (`SkillCodex` + `data/focus_rules.yml` + `[K]` `SkillCodexOverlay`):** Eliminate physical Skill/Support gem drops. Active Skills (up to 6 slots) and Supports (up to 5 per skill) are unlocked deterministically by character level / Codex Trainer without consuming inventory space and remain permanently available on that character.
  2. **Progressive Focus Budget (`StatType.FOCUS`):** Focus grows primarily through equipment progression (`baseFocus` on gear bases, `suffix_focus` explicit affix, `corrupt_focus` corruption implicit, and `focus_prism` Essence Stone) plus a modest character base (`25 + 1/level`). Support slots consume progressive Focus costs (`[0, 10, 25, 45, 70]` — provisional in YAML), letting players invest heavily in one main skill or spread supports across multiple skills. Compatibility remains strictly `SkillTag`-based with no accumulative attribute affinity or cross-skill uniqueness limits. If Focus drops during a gear swap, the Codex preserves all configured supports and deterministically deactivates excess supports in reverse priority order with clear UI signaling.
  3. **Essence Stones & Link Resonances (`data/essence_stones.yml`, `data/socket_resonances.yml`, `SocketSystemRegistry`):** Preserve PoE R/G/B sockets, golden links, socket limits (`4` Helm/Gloves/Boots, `6` Body Armour/2H, `3` 1H/Shield), and Jeweller's / Chromatic / Fusing orbs. Sockets now accept **Essence Stones** granting contextual bonuses by host gear (`Weapon` vs `Armour` vs `Shield`). Completely filling a connected socket group with matching color stones activates build-defining **Link Resonances** (including `Blood Pact` `R-R-R-B`, `Arcane Guardian` `B-B-B-R`, `Phantom Hunter` `G-G-G-B`, `Sovereign Chorus` `B-B-R-G`, plus 2L/3L/6L patterns), evaluated cleanly through `ModifierEngine` and persisted in `CharacterSaveService` (`schemaVersion: 2`).
- **Consequences:** Gives JPoE a distinct mechanical identity uniting Torchlight-style frictionless skill configuration, Diablo-style contextual socketable stones, and PoE-style link crafting — while keeping every numeric parameter YAML-configurable for playtest tuning.
