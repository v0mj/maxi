# Path "Spiegel" (Mirror) – Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:subagent-driven-development. Steps use `- [ ]`. [AGENT] = maxi-coder / maxi-coder-xhigh, [CHEF] = main session (Blockbench, game).

**Goal:** An eleventh magic path, `mirror` (German "Spiegel"), built around **reflection and copying** and drawn in **liquid chrome**. You throw attacks back, store what you reflected and fire it yourself, and fight among chrome doubles that mirror every move you make. The mastery turns your body into liquid metal: hits punch holes that flow shut again.

**User decisions (2026-12-03, interview):** core = reflection + copy; look = liquid chrome (not prism glass, no real-world reflections); copy = mob abilities **and** the last Maxi spell that hit you (PvP); doubles = they mimic you (mirrored), they have no AI of their own; mastery = a liquid-metal body: you take visible holes but no damage, and the holes regenerate. Quality bar: "sehr hochwertig" (very high quality). Every piece must look finished. No placeholder look is shipped.

**Tech stack:** Fabric 1.21.1, Mojang+Parchment, GeckoLib 4.9.5, Veil 4.5.2.

---

## Feel (binding for every task)
- **Liquid chrome, never glass.** Everything the path makes is mercury-like metal. It flows, drips, splashes into crowns and hardens into blades for an instant. Surfaces are mirror-smooth: bright sky-coloured highlights on top, a hard horizon line, dark below, sharp white specular streaks. When it moves it ripples. It never shatters like glass, it **splashes**.
- **Motion language:** chrome forms *from* something (it rises out of a puddle, grows out of the hand, runs off the body) and goes back *into* something (it melts into the floor, gets sucked back into the arm). Nothing simply pops into or out of existence.
- **Palette:** chrome is not a texture colour but the material below. UI and particles use silver #C9CED6, bright #F4F7FB, deep steel #3A3F48 and a cold cyan rim #8FE3FF (only as thin accents and glow). The path colour (UI) is `0xC9CED6`.
- **Sound (vanilla, layered):** forming metal `BUCKET_EMPTY_LAVA` (pitch 1.4) + `HONEY_BLOCK_SLIDE`; hardening `TRIDENT_RETURN` / `ANVIL_PLACE` quiet, high pitch; reflection `AMETHYST_BLOCK_RESONATE` + `SHIELD_BLOCK` + `TRIDENT_HIT`; splash/holes `HONEY_BLOCK_BREAK` + `SLIME_SQUISH` low; perfect parry `BELL_RESONATE` high + `EXPERIENCE_ORB_PICKUP` very low pitch.
- **Particles:** a custom `maxi:mercury_drop` (small chrome bead that falls and splashes, drawn with the chrome material) and `maxi:mercury_splash` (a crown ring). Vanilla `ELECTRIC_SPARK` / `END_ROD` only as tiny glints.
- **PvP:** reflected damage against players is halved, and copied player spells run at 60 % power. Nothing breaks blocks.

## The chrome material (heart of the look)
A Veil shader `maxi:mirror/chrome` (assets/maxi/pinwheel/shaders/program/mirror/), built like `decay/corruption`, with RenderTypes in `MirrorMaterials.java` (pattern: `DecayMaterials` + `BoneMaterials.veil`):
- **Procedural environment reflection.** No texture is needed. Reflect the view vector on the view-space normal and map the reflected direction to a fake environment:
  - upper half: sky colour (fog/sky uniforms from Veil/vanilla, so it is tinted by biome and time of day) brightening to white near the top;
  - a sharp horizon band;
  - lower half: dark steel with a faint ground tone.
  - Add 2–3 hard white specular streaks (anisotropic smears along the view-up axis) and a Fresnel rim in cyan #8FE3FF.
- **Ripple:** world-space time-based normal perturbation, low amplitude, so the metal looks liquid. A per-vertex `liquid` factor (vertex alpha or a second uv channel) scales it: 0 = hard blade, 1 = flowing.
- **Form/melt:** dissolve threshold from the vertex colour (like the decay dissolve), with a bright cyan edge where the metal is growing or melting.
- **Holes (mastery):** up to 16 sphere uniforms (centre in model space, radius, age). Fragments inside a sphere are discarded. A thin raised bright rim is shaded at the sphere edge, and the inside (back faces, cull off) is shaded darker chrome, so the body reads as a liquid metal shell with holes.
- The texture (if bound) only gives alpha cutout and a faint luminance detail (seams, the player skin's shape), max 15 % influence.
- **Fallback** when Veil cannot build the type: `RenderType.entityTranslucent` with a silver tint (it must not crash or show the missing texture).

---

## Core mechanics

### Resource: Quecksilber (`mercury`, unit "Hg")
- Max 100 (+25/+25 from passives). It regenerates slowly (2/s), plus **+12 per successful reflection** and +4 per hit taken during the mastery.

### Reflection (the parry)
- Skill `mirror_parry` opens a **0.35 s window** (0.5 s with the passive). A chrome disc grows out of the forearm in front of you (model `mirror_disc`, ~1.2 blocks), held up.
- **Projectiles** that hit the disc's cone (70°) inside the window are turned around: velocity reversed and aimed at their shooter (slight homing), owner = you, damage ×1.5. Arrows, tridents, fireballs (small/large), wither skulls, shulker bullets, wind charges, snowballs and potions are covered. Maxi spell projectiles (entities) are reflected the same way where they are entities.
- **Melee** hitting you inside the window: the damage is cancelled, the attacker takes it back (×1.0) plus a strong knockback and a chrome splash on their body.
- **Beams/area effects** (guardian beam, warden sonic boom, evoker fangs under you, creeper blast, Maxi hitscan spells): blocked (damage cancelled) and **stored**, not returned.
- **Perfect parry** (the first 0.12 s of the window): time slows client-side for 6 ticks (camera FOV pull + a desaturated flash, the world keeps running on the server). The disc rings and the reflected attack is doubled.
- **Every successful reflection stores an Abbild (copy)** of the attack (see below). If parry is cast with nothing coming, the disc melts back with no cost refund.

### Abbild (the copy)
- Slots: 1 (2 with the passive). The HUD shows the stored copy as a small chrome icon next to the skill bar (the mob's head item or the spell's icon, tinted chrome).
- `mirror_copy` fires the stored copy from you, in chrome, once. Copies expire after 60 s.
- **Mob abilities** (`MirrorCopies.java`, one entry per kind; the visuals are the vanilla effect plus chrome droplets):

  | from | copy |
  |---|---|
  | skeleton/stray/bogged | volley of 5 chrome arrows (stray: slowness, bogged: poison) |
  | creeper | chrome blast at the aimed spot (no block damage) |
  | blaze | 3 fireballs |
  | ghast | big fireball |
  | evoker / evoker fangs | fang line |
  | warden | sonic boom |
  | guardian | beam (1.5 s) |
  | shulker | 3 homing bullets |
  | breeze | wind charge burst |
  | witch | splash of the potion that hit you |
  | wither | 3 wither skulls |
  | spider/cave spider | web shot (slows, no block placed) |
  | zombie/husk/other melee | "mirrored blow": a chrome fist strikes the target 4× |
  | any other | mirrored blow |

- **Player spells:** the last Maxi skill that damaged you (taken from the damage source / `SpellDamage` context) is stored by skill id. `mirror_copy` casts it through the skill registry as you, at 60 % power, ignoring its own resource cost and the path requirement, with a chrome flash at the hand. Mastery skills cannot be copied (they are stored as a mirrored blow).

### Doubles (Spiegelbilder)
- An entity `MirrorDouble` (paths/mirror, not living, no save) with the owner UUID and a slot index, synced.
- It stands in a ring around the owner (slots at ±60°, ±120° from the facing, 2.2 blocks; 2 doubles base, 3 and 4 with passives). It **mirrors** the owner: its position is the owner's position reflected across the owner's facing plane for its slot, and its facing is mirrored. Mirrored means a true mirror image (left and right swapped), which is what sells it.
- **It draws the owner's own model** (vanilla player model or the PlayerRig during clips, including held items, armour and pose), mirrored with `scale(-1, 1, 1)`, through a `MultiBufferSource` wrapper that swaps every RenderType for the chrome type (keeping the texture for alpha). Cull is off, because the mirrored winding flips.
- **It echoes:** whenever the owner lands a melee hit, each double strikes the nearest living thing within 2.5 blocks of itself at 40 % damage. When the owner casts a skill of this path (and the skills listed as echo-able: shards, lance), each double casts it from its own position at 35 % power. Other paths' skills are not echoed.
- It **forms** from a puddle rising at its slot (0.4 s), and **melts** back into a puddle that runs to the owner when it ends or the owner gets too far (> 6 blocks: it flows after them on the ground as a chrome stream and re-forms).
- Doubles take no damage. A hit on them splashes (holes like the mastery body, 1 s) and the attack is reflected if the owner's parry window is open.

### The chrome body (passive look, like the Decay body)
- With path level the owner's own skin turns to chrome, with an organic, flowing edge: tier 1 (level 1) fingertips; tier 2 (6) hands and forearms; tier 3 (12) arms, shoulders, a seam up the neck; tier 4 (20) half the face (one side, the eye goes blank chrome). Drawn as a layer over the player model with the chrome material, masked by a per-tier mask texture painted in Blockbench (`textures/entity/mirror_body_t1..t4.png`, alpha = chrome). The edge ripples. Never a drawback. Reset with the path.

---

## Skills
| id | Name DE | Kind | What |
|---|---|---|---|
| mirror_parry | Spiegeln | ACTIVE | The parry (above). Short cooldown (1.2 s). |
| mirror_copy | Abbild | ACTIVE | Fires the stored copy (above). |
| mirror_doubles | Spiegelbilder | ACTIVE | 20 s of doubles (above). |
| mirror_shards | Quecksilberklingen | ACTIVE | A fan of 5 chrome droplets flung from the hand; mid-flight each stretches into a blade (model `mirror_blade`). On hitting a block they **ricochet once** (true reflection off the face normal), then splash. Echo-able. |
| mirror_wall | Spiegelwand | ACTIVE | Liquid chrome surges out of the ground into a curved mirror wall (5 wide, 3 high, model `mirror_wall`). For 8 s every projectile that hits it is reflected back at its shooter. Creatures touching it are pushed back. Melts back into the ground. |
| mirror_lance | Quecksilberlanze | ACTIVE | Your arm stretches into a long liquid-metal spike (12 blocks, model `mirror_lance`, grows segment by segment in 4 ticks): it stabs the first creature in line (big damage); hold the key to **reel**: pulls you to the target (if it is heavier or a wall) or the target to you. Echo-able. |
| mirror_prison | Spiegelkabinett | ACTIVE | Four chrome panels rise around the target (model `mirror_panel`) and close into a box for 4 s. Inside: its projectiles and melee hit itself. Its **chrome reflections** step out of each panel and punch it (4 mirrored copies of the target's own model, made the same way as the doubles). |
| mirror_flow | Spiegelsprung | ACTIVE | You melt into a chrome puddle (0.3 s), flow along the ground (fast, under creatures, through 1-block gaps) to the aimed spot or to one of your doubles (swap places with it) and re-form there. Invulnerable while flowing. |
| mirror_liquid | Flüssiges Metall | MASTERY | See below. |
| mirror_p_cap1 / cap2 | Tiefes Quecksilber I/II | PASSIVE | +25 max mercury each |
| mirror_p_regen | Fließender Glanz | PASSIVE | Regen 2 → 3.5/s |
| mirror_p_window | Perfekte Parade | PASSIVE | Parry window 0.35 → 0.5 s, perfect window 0.12 → 0.18 s |
| mirror_p_third | Dritter Spiegel | PASSIVE | +1 double (3) |
| mirror_p_fourth | Vierter Spiegel | PASSIVE | +1 double (4), needs third |
| mirror_p_skin | Spiegelhaut | PASSIVE | 15 % of any melee damage you take is reflected to the attacker (always on) |
| mirror_p_memory | Doppeltes Abbild | PASSIVE | 2 copy slots |

Tree: two branches like Decay. **Reflect** (left: parry, wall, prison, skin, window) and **Copy** (right: copy, doubles, shards, lance, flow, third/fourth, memory). Mastery at the top. Rarity: **RARE**. Loot: Ancient City, End City, Trial Chambers (ominous vault). Urgrund can drop it.

### Mastery: Flüssiges Metall (liquid-metal body)
- **Activation cutscene** (about 2.5 s, CalamityCutscene/RipClient style, camera only, the player keeps control after):
  1. Chrome rises from the feet up the body in a flowing front, with a rippling edge (the form/melt threshold).
  2. Close-up of the face: the chrome closes over it and the eyes go blank silver.
  3. Pull back: the arms run into long blades and back to hands. Ring splash on the ground.
- **20 s:** the whole body is liquid chrome (the chrome body layer at full coverage).
  - **Hits do no damage.** Every hit (melee, projectile, explosion) punches a **visible hole** into the body where it struck. The hole opens with a crown splash outward (droplet particles fly off in the hit direction), the edge ripples, and over 1.2 s it **flows shut**: the radius shrinks with an ease-out and the rim brightens as it closes. Projectiles pass *through* the hole and keep flying. Holes are synced (bone/local position, radius, start tick) so every player sees them.
  - **Blades:** your melee attacks reach +1.5 blocks and hit 1.5× harder; the arm visibly runs into a blade for each swing (a rig clip `mirror_blade_swing` + model `mirror_arm_blade` attached to the hand bone) and back.
  - **Flow:** `mirror_flow` costs nothing and has no cooldown.
  - Damage that would kill you during the mastery is ignored. Fall damage is replaced by a splash (you land as a puddle and re-form).
- **End:** the chrome runs down the body and into the ground. The body layer goes back to the passive tier.
- Hostile status effects do not apply during the mastery. Mercury +4 per hit taken.

---

## Models [CHEF] (Blockbench, generator `tools/gen_mirror_models.js`, chrome material, no painted colour beyond a light/dark mask)
`mirror_disc` (parry disc, rippling rim, bone `ring` for the wobble), `mirror_blade` (droplet that stretches; bones `drop`, `edge`, clip `stretch`), `mirror_wall` (curved wall, 5 segments, surge clip `rise`, melt clip `melt`), `mirror_lance` (8 segments, tip, grow clip), `mirror_panel` (tall slab with a rippling face), `mirror_arm_blade` (forearm-length blade for the mastery), `mirror_puddle` (flat irregular puddle, ripple clip, used for forming, melting and flow), `mirror_splash` (crown ring), body masks `mirror_body_t1..t4.png` (64×64 player-skin layout), grimoire icon `grimoire_mirror`, 16 skill icons (Light/Life icon style).

---

### Task 1 [AGENT, maxi-coder]: Path skeleton
**Hook-in points:** the checklist at the end of `docs/superpowers/plans/2026-12-03-fate-path.md` (same list, Fate is now the template, and its line numbers have drifted, so search).
- [ ] `PathType.MIRROR("mirror", 0xC9CED6)` **at the end** of the enum.
- [ ] All exhaustive switches. Resource `mercury` in MagicData (field, max, reset, save/load, clamp, awaken fill, /maxi fill), regen.
- [ ] Config map `MIRROR` (costs, cooldowns, windows, damage, PvP factors from this plan).
- [ ] `mirrorTree()` (two branches as above), `MirrorSkills.register()` with stub skills (sound + particle) so it builds.
- [ ] ChargeStance gain + swirl (silver dust + END_ROD glints), ChargeAura. GrimoireTier RARE, awaken sound, loot, Urgrund, `MaxiCommands.PATHS`, `LightDemo.prepareMirror` + prefix `mirror`.
- [ ] gen_lang.py: path, unit (Hg), cost, entity names, grimoire, all skills and descriptions DE/EN. Rerun. **Careful:** `msg.maxi.mirror.*` and `item.maxi.oblivion_mirror` already belong to the Mirror of Oblivion item. New path messages go under `msg.maxi.mirrorpath.*`.
- [ ] Build green. Report.

### Task 2 [AGENT, maxi-coder-xhigh]: Chrome material + doubles
- [ ] Veil shader `mirror/chrome` as specified (procedural environment reflection, specular streaks, Fresnel rim, ripple, form/melt threshold, hole spheres as uniforms). `MirrorMaterials.chrome(tex)`, `chromeSolid`, fallback.
- [ ] `ChromeBuffers`: a `MultiBufferSource` wrapper that maps any RenderType to the chrome type (texture kept for alpha).
- [ ] `MirrorDouble` entity + renderer: owner mirrored with scale(-1,1,1), forming/melting via the threshold, slot positions, mirrored motion, the stream when far, echo hooks (server: melee echo + skill echo API `MirrorDoubles.echo(owner, skillId, power)`).
- [ ] Particles `mercury_drop`, `mercury_splash` with the chrome material.
- [ ] Dev: `/maxi demo show mirror_chrome` (a row of test shapes in chrome, to judge the material), `mirror_doubles`. Build green, report what was not seen in game.

### Task 3 [AGENT, maxi-coder]: Parry + copy
- [ ] `MirrorParry.java`: window state per player, projectile interception (projectile tick hook / `ProjectileImpact` mixin, like Distortion near-miss), melee interception (ServerEvents hurt hook, before damage), beam/area blocking, perfect parry + client slow-mo flash (S2C), mercury gain, juice.
- [ ] `MirrorCopies.java`: copy slots, the mob table above (each entry real, with chrome droplets), the player-spell copy through the skill registry at 60 %, expiry, HUD sync (S2C with the kind for the icon).
- [ ] HUD: copy icon next to the skill bar (oωo or the existing SkillHud drawing).
- [ ] Demo `mirror_parry` (foes shoot/strike at you on a timer; the demo forces a perfect parry once), `mirror_copy_<kind>`. Build green, report.

### Task 4 [AGENT, maxi-coder]: Skills
- [ ] shards (ricochet off the face normal), wall, lance (+ reel), prison (+ mirrored copies of the target using Task 2's renderer path), flow (puddle travel, swap with a double), passives. Echo calls for shards/lance. Models are named above. If a model is missing, the renderer falls back to a chrome cube, never the missing texture.
- [ ] Demos per skill. Build green, report.

### Task 5 [AGENT, maxi-coder-xhigh]: Chrome body + mastery
- [ ] Body layer: passive tiers by level with the masks, rippling edge (threshold), full coverage during the mastery.
- [ ] Mastery: activation cutscene (camera only), hole system (server: hit → hole record, damage cancelled, projectile passes through; S2C sync; client: hole spheres to the shader in model space per body part, splash particles in the hit direction, flow-shut over 1.2 s), blades (rig clip + arm blade model on the hand bone), flow free, death and fall protection, the end melt.
- [ ] Demo `mirror_liquid` (foes and skeletons attack you for 8 s, so holes appear and close). Build green, report.

### Task 6 [CHEF]: Models, masks, icons
- [x] `tools/gen_mirror_models.js`: all models above, judged in Blockbench (2026-12-03). In game with the chrome material: pending.
- [x] Body masks t1–t4 (`tools/mirror_body_masks.js`), opaque white = chrome, arms masked by rows (fits wide and slim).
- [x] Grimoire icon (`grimoire_icons_art.js`) + 17 skill icons (`tools/mirror_icons_art.js`). The grimoire model JSON must point to `maxi:item/grimoire_mirror`.

### Task 7 [CHEF]: Check in game, film
- [ ] backup, restart, `/maxi path mirror`, stills per skill (check.ps1), a real parry with real input against a skeleton, doubles echoing a real melee swing, holes closing on the mastery.
- [ ] `tools/showcase-mirror.ps1` (copy of showcase-fate), film, send.

**Order:** 1 → (2 ∥ 3 ∥ 6) → (4 ∥ 5) → 7. Task 3 must not touch rendering files; Task 2 owns `MirrorMaterials`, `ChromeBuffers`, `MirrorDouble*`, the particles; Task 4 and 5 only use them.
