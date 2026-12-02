# Bone path visual overhaul (0.31.0) – report

Style guide: `docs/bone-style.md`. Stills: `docs/baselines/bone/before_*.png` (0.30) vs. `after_models.png`, `after_sovereign.png`.
Status: **tested** = seen working in the dev client (stills/film), **built** = compiles and loads, nothing in the log.

## A. Abilities
All 9 run in game after the change (sweep 2026-12-02: m1, spear, prison, armor, storm, impale, wings/vault, sentinel, sovereign); no
exceptions in the log. Damage, cooldowns, costs, targeting, progression and networking unchanged. One deviation: the Sovereign
also spawns a purely visual `BoneEntity` kind `CIRCLE` (6) that follows the caster on the ground (no gameplay effect).

| Ability | New visuals | Status |
|---|---|---|
| Spear, impale, vault, sovereign formations (pillars) | painted knuckled tusk on stone slabs, glowing runes, eruption clip with overshoot | tested |
| M1 javelin, storm/sentinel/splinter spears | painted spear with gold bands and a spectral tip | tested (small on screen) |
| Prison | painted ribcage, spirit cores, gold crown on the arch | tested |
| Sentinel | own crowned skull with spirit eyes (vanilla skull removed), rune vertebrae | tested |
| Sovereign | three turning rings of light under you + pillar ring | tested |
| Armor (overgrowth), storm (rip skeleton) | unchanged models (already painted); new shard/mote particles | built, particles tested |

## B. Models (`tools/gen_bone_painted.js`, Blockbench → `geo/bone_*.geo.json`, `blockbench/bone_*.bbmodel`)
pillar (24 cubes), javelin (10), prison (115), wall (23, no ability uses the WALL kind), sentinel (38), circle (3). Cubes only:
GeckoLib 4.9.5 does not render Blockbench meshes (`poly_mesh` is parsed, never baked).

## C. Textures (`textures/entity/bone/<model>.png` + `<model>_glow.png`)
Painted per face in Blockbench from the style-guide palette (ivory ramp lit top-left, grooves, ground stain, stone with cracks,
gold bands, charcoal), every face its own UV rect at 1 texel per pixel. Glow masks: runes and spirit cores only (circle: rings).

## D. Animation clips
pillar `rise` (bent burst, whip straight, overshoot) + `loop`; prison `rise`/`loop`; sentinel `rise` (head lifts) / `loop` (slow nod);
circle `rise` (unfurls) / `loop` (rings counter-rotate). Sound and particle keyframes in the clips, played by
`BoneEntity` handlers. Player-rig casting clips: unchanged.

## E. Render systems and shaders
Veil program `maxi:bone/spectral` (`pinwheel/shaders/program/bone/`): texel-locked scrolling shimmer, fresnel rim for ghost parts
(mask alpha 128), dissolve by vertex alpha with a bright edge, fog fade, output capped at mask × tint (no hidden gain).
Render types `maxi:bone/spectral` and `spectral_bloom` (`pinwheel/rendertypes/bone/`), Java `BoneMaterials` with fallback to the
vanilla additive glow. Not done: shockwave/distortion post pass.

## F. Particles and geometry
`maxi:bone_shard` (painted splinters: tumble, bounce once, settle; world-lit) and `maxi:spectral` (rising motes, additive), sprites
from `tools/bone_particles_art.js`; both under the shared particle budget. Replace the vanilla bone item/block crumbs everywhere.

## G. Sound
`sounds.json`: `maxi:bone.erupt`, `bone.crack`, `bone.rune`, `bone.summon` (tuned vanilla sounds) with DE/EN subtitles.
Not verified by ear.

## H. Files
New: BoneMaterials, BoneParticle, ModSounds, sounds.json, pinwheel shader/rendertypes, textures/entity/bone/*, particle sprites,
tools gen_bone_painted.js, bone_particles_art.js, nofocus.ps1, keep-focus.ps1. Changed: BoneRenderer (painted + glow passes, vanilla
skull removed), BoneEntity (CIRCLE, keyframe handlers), Ossuary (particles, sounds, circle), LightDemo (stage floor repair),
ModParticles, MaxiClient, gen_lang.py, check/film/snap/restart-game.ps1 (never focus the game). Removed: nothing.

## I. Build and runtime
`gradlew build` OK; dev client loads with no Maxi errors; every ability cast in game.

## J. Screenshots
`docs/baselines/bone/after_models.png`, `after_sovereign.png`.

## K. Limitations / known issues
- Javelins are small on screen; no trail yet.
- No Fabric GameTests and no automated baseline diff yet.
- Unknown what knocked the hole in the demo stage; the demo now refills the floor.
- With an Iris shaderpack the glow falls back to plain additive (Veil bloom is skipped).

## L. Performance
Painted models are 3–115 cubes, two passes each; shards/motes go through the 90-per-tick particle budget.

## M. Next steps
Javelin spectral trail; shockwave post pass for pillar eruption; GameTests for spawn/cleanup of every kind; player-rig clips with
anticipation; paint the overgrowth/rip glow masks into the spectral shader.
