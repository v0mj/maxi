# Life path visual overhaul – report

Plan: `docs/superpowers/plans/2026-12-03-life-rework.md`. Style guide: `docs/life-style.md`.
Stills: `docs/baselines/life-before/` (old) vs. `docs/baselines/life/` (Blockbench shots of every model, icons, particles).
Status: **not seen in game** – nothing of this rework has been looked at in the dev client yet.

## A. Abilities
Gameplay, hitboxes, cooldowns, costs and networking unchanged. Only the look, the sounds and the balance (B) changed.

## B. Balance
Healing and damage −20 % across Life (`Config.java` defaults; done before the visual work).

## C. Models (`tools/gen_life_painted.js`, Blockbench MCP)
One script builds all 10 Life models; `LP_ONLY` limits which ones run. Cubes only (GeckoLib 4.9.5 does not draw meshes).
Each keeps its role, size and footprint.

| Model | Notes |
|---|---|
| `grove_tree` | Lifetree, the benchmark |
| `grove_orb` | SEED and FRUIT |
| `grove_thorns`, `grove_roots`, `grove_wall`, `grove_blossom` | |
| `grove_giant` | `grow` is the old rise-and-slam, hit tick 18 unchanged |
| `grove_circle` | GROVE and SPRING; bones `tuft0..11` are counter-scaled by `GroveRenderer` so they don't stretch |
| `grove_cocoon` | same bones as before; clips `wrap` / `pulse` / `bloom` kept (Rebirth cutscene), the animation file is not rewritten; copy in `blockbench/old/grove_cocoon.animation.json` |
| `druid_staff` | geo/animations `druid_staff`, texture `life/staff` |

Old hand-made models: `blockbench/old/*_handmade.bbmodel`.

## D. Textures (`textures/entity/life/<name>.png` + `<name>_glow.png`)
Every face its own UV rect. Material from the cube-name prefix: `bark`, `heart`, `leaf`, `pod`, `soil`, `thorn`, `bloom`, `sap`, `moss`.
Flags: `_v_` = sap veins in the bark grooves (glow mask), `_h_` = husk (no moss, no cut-end rings).
Painter: smooth noise in world space, colours blended between palette stops, **no dither** (the user said dither reads as noise).
Bark grooves are counted per face, the same count on every segment, so they run on across segments.

## E. Animation clips
Every grove kind except tree and cocoon: `grow` (once) → `idle` (loop) → `wither` (last 12 ticks; tree 24).
Effect keyframes: sounds `maxi:life.grow`, `life.bloom`, `life.heal`, `life.snap`; particles `maxi:life_leaf`, `life_petal`,
`life_pollen`, `life_splinter`.

## F. Render
`GroveRenderer` draws every kind painted: `LifeMaterials` solid + sap + sap bloom (Veil `maxi:life/sap`), with a sap grow-in per kind,
and a spring-green point light. `DruidStaffRenderer` painted too. `MaterialPasses` is now used only by Blood (BloodScythe, Night).

## G. Particles, aura, icons
- Sprites: `tools/life_particles_art.js`, 16 sprites 8×8 (`life_leaf/petal/pollen/splinter_0..3`). Particle tints white.
- Quasar emitters `nature_leaves`, `nature_petals`, `nature_motes` and the new `nature_dust` use the life sprites.
- `ChargeAura` + `ChargeStance` nature: spring green with `life_*` particles (no gold).
- Icons: `tools/life_icons_art.js`, 15 icons `textures/gui/skill/nature_*.png`; old ones in `blockbench/old/icons/`. Lone glow motes dropped.

## H. Smoothing (all paths, same session)
- `gen_calamity_models.js`: tiles are blended gradients, no dither.
- `gen_bone_painted.js`: ramp without dither; bone prison ribs 16 short pieces per side, segment overlap 0.2 w.
- `tools/smooth_fx_textures.js`: sigma filter on FX textures (`FX_SUB=''` = `textures/entity` itself); backups in
  `blockbench/old/<sub>/`. `bone_overgrowth.png` and `rip_skeleton.png` filtered with it.
- Time, Mirror and Fate generators repainted smooth.
- Stills: `docs/baselines/smooth/`.

## I. Build
Java changes are in (GroveRenderer, DruidStaffRenderer, LifeMaterials, ChargeAura, ChargeStance, NatureFxClient, Config).
No game started for this rework.

## J. Open
- Not seen in game: everything above (models, sap shader, clips, particles, sounds, aura, icons, smoothed textures).
- Film every skill and compare with `docs/baselines/life-before/`; `tools/logscan.ps1` after.
- Release only when the user asks.
