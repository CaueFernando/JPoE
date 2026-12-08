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
