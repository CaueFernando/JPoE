# J-Path Of Ednaldo (JPoE) — 3D Runtime Models Directory

All runtime 3D models are loaded automatically in GLB (glTF 2.0 binary) format
by `ModelRegistry3D` with automatic scale/ground normalization and Mixamo bone attachment.

## Directory Structure

- `models/characters/` — Playable class 3D models (rigged Mixamo skeletons + animations)
  - `pedreiro.glb`   (Pedreiro — Strength)
  - `secreto.glb`    (Secreto — Dexterity, Sword & Shield animation set)
  - `macumbeira.glb` (Macumbeira — Intelligence, Magic attack & area animation set)

- `models/enemies/` — Monster & Boss 3D models
  - `zombie.glb`
  - `zombie2.glb`
  - `spitter.glb`
  - `hillock.glb`

- `models/weapons/` — Equippable 3D weapons & shields (normalized grip pivot at origin)
  - `weapon_axe.glb`
  - `weapon_club.glb`
  - `weapon_dagger.glb`
  - `weapon_shield.glb`
  - `weapon_sword.glb`
  - `weapon_wand.glb`

## Notes
- Raw `.fbx` sources and 2D icon reference sheets do NOT belong in `models/`;
  processed 2D icons live under `src/main/resources/assets/textures/icons/`.
- Any missing `.glb` automatically falls back to stylized procedural PBR geometry.
