# Path "Leben" (Life, ID `nature`) – Visual Rework + Balance – Implementation Plan

> **Status 2026-12-03:** all code, models, textures, particles, sounds, icons and balance are done (report: `docs/life-overhaul.md`).
> Still open: (1) in-game check of every Life skill and the staff (stills day + night; nothing seen in game yet),
> (2) film every skill and compare with `docs/baselines/life-before/`, `tools/logscan.ps1` clean, (3) release only when the user asks.

> Steps use `- [ ]`. [AGENT] = maxi-coder / maxi-coder-xhigh, [CHEF] = main session (Blockbench, game).

**Goal:** Life looks as finished as Bone and Time. Today all 10 Life models (`druid_staff`, `grove_{tree,orb,thorns,roots,wall,blossom,giant,circle,cocoon}`) are hand-built, have no generator script, and every face stretches a whole vanilla block texture (`dark_oak_log`, `azalea_leaves`, `flowering_azalea_leaves` through `MaterialPasses`). Particles are borrowed vanilla sprites (azalea, cherry, gold `holy_dust`), sounds are plain vanilla, clips have no sound or particle keyframes.

**User decisions (2026-12-03, interview):**
- Scope: **Life only**. Blood (also on `MaterialPasses`) gets the same treatment later; `MaterialPasses` stays for Blood.
- Quality bar: **"as high quality as Bone"** for models, textures, particles, sounds and animation.
- Models: **rebuilt by a Blockbench MCP script** (`tools/gen_life_painted.js`, pattern `gen_bone_painted.js`). Redesigned shapes, but each model keeps its **role, size and footprint** (hitboxes and gameplay unchanged).
- Textures: **every face its own painted UV rectangle** (Bone layout, 1 texel per model pixel), plus a `_glow` mask.
- Glow: **own Veil shader `maxi:life/sap`**. Colour **spring-green with a pale white-green core, no gold** (Earth, Fate, Light are gold).
- Particles: painted **leaves, petals, pollen motes, bark splinters** (replace azalea/cherry/`holy_dust` sprites).
- Sounds: layered, pitched vanilla events in `sounds.json` (like `bone.*`): **`life.grow`, `life.bloom`, `life.heal`, `life.snap`**. The 4 amethyst calls in `Druid.java` go away.
- Animation: every model gets **grow / idle / wither** clips with sound and particle keyframes (anticipation → action → hold → follow-through).
- Charge aura (`ChargeAura.nature`): **restyled** to match.
- Skill icons: **all 15 redrawn** in Blockbench (`tools/life_icons_art.js`).
- Balance: **healing and damage −20 %** across Life.
- Order: style guide + before-pictures → **Lifetree benchmark, user approves** → the other 9 → particles/sounds/aura/icons → balance. Each model checked in Blockbench, in game (stills) and on film. **No release until the user says.**

---

## Task 0 – Style guide and before-pictures [CHEF]
- [x] `docs/life-style.md` (palette, materials, shapes, glow rules, effects, animation) — pattern `docs/bone-style.md`.
- [x] Before-pictures of every Life skill and the staff: `tools/check.ps1` / `snap.ps1`, saved under `docs/baselines/life-before/`.

## Task 1 – Benchmark: Lifetree [CHEF]
- [x] `tools/gen_life_painted.js`: builds groups/cubes in code (cubes only, GeckoLib 4.9.5 does not draw meshes), material from cube name prefix (`bark_`, `heart_`, `moss_`, `leaf_`, `bloom_`, `root_`, `stone_`; `_v_` = sap vein in the glow mask), `layout()` per-face shelf packing, `paintFace()` canvas painting, glow mask canvas. `LP_ONLY` limits which models run. Exports `.bbmodel`, `geo/grove_tree.geo.json`, `animations/grove_tree.animation.json`, `textures/entity/life/tree.png` + `tree_glow.png`.
- [x] Clips `grow` (roots break the ground, trunk rises with overshoot, crown unfurls), `idle` (sway, sap pulse), `wither` (leaves drop, bark greys, sinks) with `life.*` sound and particle keyframes.
- [x] `client/render/LifeMaterials.java`: `solid(tex)` (`entityCutoutNoCull`), `sap(glow)` / `sapBloom(glow)` via `BoneMaterials.veil()` with `HolyRenderTypes` fallback.
- [x] Veil: `pinwheel/rendertypes/life/sap{,_bloom}.json`, `pinwheel/shaders/program/life/sap.{json,vsh,fsh}`: mask-driven; sap flows along veins (scroll along the mask's vein direction), slow pulse, grow-in from the bottom (vertex alpha = grow progress, bright green edge), wither out (desaturate + dissolve from the tips), fog fade, output ≤ mask × tint.
- [x] `GroveRenderer`: painted kinds use `LifeMaterials` (solid + sap), others keep `MaterialPasses` until rebuilt. Point light colour to spring-green.
- [ ] Check: Blockbench screenshots (front/side/top), in-game stills (day + night), film. **User approves before Task 2.** (Blockbench shots done: `docs/baselines/life/`; in game and film open.)

## Task 2 – The other 9 models [CHEF] – done
Same pipeline, same palette, in this order: `druid_staff` (first-person and GUI too), `grove_orb` (seed + fruit), `grove_thorns`, `grove_roots`, `grove_wall`, `grove_blossom`, `grove_giant`, `grove_circle` (Grove + Spring), `grove_cocoon` (keep clips `wrap` / `pulse` / `bloom` names, Rebirth cutscene depends on them). Then delete Life's use of `MaterialPasses`.

## Task 3 – Particles and sounds [AGENT + CHEF]
- [x] Sprites painted in Blockbench (`tools/life_particles_art.js`): `life_leaf` (4 frames), `life_petal` (4), `life_pollen` (4, additive), `life_splinter` (4). Register in `ModParticles`, particle JSONs, client provider (pattern `BoneParticle`).
- [x] Quasar emitters `nature_leaves` / `nature_petals` / `nature_motes` switch to the new sprites; `NatureFxClient.burst` drops `holy_dust` for pollen.
- [x] `sounds.json`: `life.grow` (rooted dirt / wood / hanging roots, low pitch), `life.bloom` (cherry + azalea leaves, high), `life.heal` (berry pick + soft layers), `life.snap` (wood break / bamboo / sweet berry, mid-low). Subtitles via `tools/gen_lang.py`. `ModSounds` entries. Replace the amethyst calls in `Druid.java`.

## Task 4 – Charge aura and icons [CHEF]
- [x] `ChargeAura.nature`: new leaves/petals/pollen, spring-green disc.
- [x] `tools/life_icons_art.js`: 15 new 16×16 icons in the new palette → `textures/gui/skill/nature_*.png`.

## Task 5 – Balance −20 % [AGENT] – done
`Config.java` defaults: damage `nature_seed` 5→4, `nature_roots` 1.5→1.2, `nature_wall` 2→1.6, `nature_giant` 16→12.8, `nature_grove_slam` 8→6.4; healing `nature_seed_heal` 2→1.6, `nature_tree_heal` 2→1.6, `nature_fruit_heal` 6→4.8, `nature_blossom_heal` 8→6.4, `nature_grove_heal` 1→0.8, `nature_rebirth_heal` 8→6.4. Check whether existing `config/maxi.json` files keep old values (they may override defaults) and handle that.

## Task 6 – Wrap-up [CHEF]
- [x] `DESIGN.md` Life section (colour, look), `HANDOFF.md`, `docs/life-overhaul.md` report (pattern `bone-overhaul.md`).
- [ ] Film every skill, compare with before-pictures. `tools/logscan.ps1` clean. Release only on request.
