# Quecksilberblüte (`mirror_bloom`): one showpiece chrome ability

User: "make the greatest visual you can with 1 singular new chrome ability, put all your effort into it".
This is the Mirror path's showpiece. The quality bar is a game trailer shot: everything is chrome geometry, nothing is a flat sprite.

## The picture (what the player sees)
The walker raises both arms. Liquid chrome climbs both arms, and mercury beads spiral up out of the ground into the hands.
The walker drops to one knee and drives both fists into the ground. A disc of liquid chrome floods outward over the floor. Out of
it, ring after ring, a **forest of chrome spikes erupts** outward to 13 blocks. Each spike is longer the further out it stands,
tilted outward like the petals of an opening flower, so the whole thing reads as a giant silver bloom with the walker at its heart.
Every foe the front passes is thrown up and **turns into a chrome statue** in mid-air. For 1.5 s the bloom stands still: a clean
mirror forest that reflects the sky, glinting. Then it melts from the rim inward. Spikes sag into puddles, the puddles stream back
across the floor into the walker, and the last bead is drawn into the hands with a chime. The statues shatter into mercury and
the foes fall.

## Timeline (ticks, 20/s; t = 0 at cast)
| t | What |
|---|---|
| 0–14 | **Gather.** Both arms chrome (`MirrorArm.both(p, 100)`). Chrome puddle under the feet grows r 0 → 2.2. Every tick 4–6 MERCURY_DROP beads rise in a spiral (r 2.5 → 0.3, y 0 → hands) into the hands (client side, from the start packet). Sound: rising hum (BEACON_POWER_SELECT pitch 0.6 → 1.4 layered with AMETHYST_BLOCK_RESONATE). |
| 14 | **Slam.** Fists hit the ground. Fx.flash (bright cyan-white), a Veil point light (cyan #8FE3FF, radius 14, brightness 3 → 0 over 20 ticks, see HolyFxClient for Veil lights), Net.shake (strength 0.6, 10 ticks, radius 24), sound stack: ANVIL_LAND pitch 0.5, TRIDENT_THUNDER pitch 1.5 vol 0.7, GENERIC_EXPLODE vol 0.4 pitch 1.6, AMETHYST_CLUSTER_BREAK ×3 with pitch spread. MERCURY_SPLASH crown ring at the fists. |
| 14–36 | **Bloom.** Front radius r(t) = 1.5 + 11.5 · easeOutCubic((t−14)/22). The chrome floor disc (`mirror_puddle`, flat) is always r(t)+0.8 wide. A spike is born when the front passes its radius. |
| 36–66 | **Hold.** Spikes stand as a clean mirror (low liquid). Every 3 ticks, 2 random spike tips glint (END_ROD + a small flash). A slow ripple runs outward over the spikes every 10 ticks (liquid bump per spike by radius). |
| 66–96 | **Melt.** From the rim inward (by radius, 20 ticks spread): each spike sags (bends down, shortens, liquid up to 1.2) in 8 ticks into a small puddle. Every 4th spike leaves a puddle that slides toward the walker, shrinking, and is gone when it arrives. The floor disc shrinks back to r 0. |
| 96 | **Absorb.** Last chime (AMETHYST_BLOCK_CHIME pitch 1.8), MERCURY_DROP burst into the hands, the arm pulse ends 6 ticks later. |

## The spikes (generated from one seed, same on client and server)
- Rings from r = 2.2 to 13 every 1.35 blocks. Per ring n = round(2πr / 1.5) spikes, the angle jittered ±0.3 of a step, r jittered ±0.35.
- Length L = lerp(1.4, 5.0, (r−2.2)/10.8) · rand(0.75, 1.25). Thickness = lerp(1.3, 2.4, same) · rand(0.85, 1.15) (lance model scale, like LANCE_THICK).
- Tilt: outward from the vertical by lerp(12°, 38°, same) + rand(−6°, 6°); a twist round its own axis rand(0, 360°).
- Spikes on a block that is not solid ground (air below, water, a wall in the way: raycast down 3 blocks from r, y+2) are skipped.
- Rise: 3 ticks with an elastic overshoot (length 0 → 1.18 → 0.95 → 1.0 over 6 ticks), liquid 1.3 while rising, settling to 0.25.
- At birth (only every 3rd spike, to keep the particle count sane): MERCURY_DROP spray at the tip (4 beads), MERCURY_SPLASH at the base.
- Total ≈ 220 spikes. Cull by distance (> 64 blocks) and frustum.

## Statues
- A foe (living, not the caster, `SpellDamage.canHit`) is struck when the front passes it: damage 14 · power (`SpellDamage.hurt`), thrown up (vy 0.85) and a bit outward.
- It turns into a chrome statue for 30 ticks: its id goes to the chrome set (`MirrorChromeClient`, the same `MirrorChromeS2C`; let the server send the duration, or add a second packet with ticks). On the server it is frozen in the air: no AI (Mob), no gravity, no movement, for those 30 ticks (restore everything after, also on chunk unload or death; never leave a mob without AI).
- Shatter at the end: a MERCURY_DROP burst (24 beads), a MERCURY_SPLASH crown, AMETHYST_BLOCK_BREAK pitch 1.4, then gravity returns and it falls.
- Players hit are struck and thrown but not frozen (PvP: `MirrorDoubles.pvpFactor()` on the damage).

## Code shape
- Server: `paths/mirror/MirrorBloom.java`: cast, the tick loop for each active bloom (front, strikes, statues, sounds, the melt), cleanup on server stop. One bloom per caster at a time.
- Net: `Net.MirrorBloomS2C(int caster, double x, y, z, float yaw, long seed, long startTime)` to everyone within 96 blocks.
- Client: `client/fx/MirrorBloomClient.java` keeps active blooms, generates the spikes from the seed (the shared generator lives in a common class, e.g. `paths/mirror/MirrorBloomSpikes.java`, used by both sides), spawns the client particles (gather spiral, birth sprays, glints, melt streams).
- Rendering: `client/render/MirrorBloomRenderer.java` in a world render event (after entities). It draws the GeckoLib models `mirror_lance` (spikes) and `mirror_puddle` (floor disc and sliding puddles) with a GeckoLib renderer of its own (a `GeoObjectRenderer` or the way MirrorFormRenderer renders, through `ChromeBuffers.open(new ChromeState().liquid(x))`). No raw VertexConsumer geometry. Group the spikes into a few liquid buckets, so ChromeBuffers is opened a handful of times per frame, not 220.
- Veil point light: as in HolyFxClient.
- Skill: `Skills.skill("mirror_bloom", 60, 900, Pose.SLAM, 30, MirrorBloom::cast)` in MirrorSkills. The pose clip `mirror_bloom` comes from the chef (below); wire it like Fate's: `PlayerRig.MIRROR_ANIMATIONS = animations/mirror.animation.json` for clips that start with `mirror_`. The skill's pose is played by PlayerCasting as for the other paths. If the clip file is missing, nothing breaks.
- Tree: a new ACTIVE node in the Copy branch, one row below the mastery, needs `mirror_lance`. Icon `mirror_bloom` (chef draws it; until then the node uses the lance icon).
- Lang (tools/gen_lang.py, then rerun it): name "Quecksilberblüte" / "Mercury Bloom"; description DE "Schlägt beide Fäuste in den Boden: ein Wald aus Chromdornen bricht ringförmig auf und verwandelt jeden Feind in eine Chromstatue." EN "Drive both fists into the ground: a forest of chrome spikes erupts in rings and turns every foe into a chrome statue."
- Config (Config.java + run/config/maxi.json): `mirror_bloom_radius` 13, `mirror_bloom_damage` 14, `mirror_bloom_statue_ticks` 30.
- Demo: `/maxi demo show mirror_bloom` (MirrorSkillDemo): the player stands centred on the stage, 8 husks in a ring at 4–11 blocks (NoAi for the first 10 ticks so they stand in the ring), full mercury, cast at tick 10.

## Rig clip [CHEF]
`tools/gen_mirror_poses.js` (like gen_fate_poses.js) → `animations/mirror.animation.json`, clip `mirror_bloom`, keyed over the skill's 30 pose ticks: arms rise overhead and spread (0–0.4), the walker drops to the right knee and both fists drive down to the ground (0.42–0.48, fast), holds kneeling, head up, looking out over the bloom (to 0.78).

## Done when (stills via tools/check.ps1 + a wide high shot, the chef checks)
1. Gather: chrome arms raised, beads spiralling into the hands.
2. Slam: the walker kneels, fists on the ground, flash.
3. Bloom: a ring of chrome spikes, longer outward, tilted out, on a chrome floor, foes in the air as chrome statues.
4. Hold: clean mirror spikes, readable as chrome (sky in them).
5. Melt: spikes sagging into puddles that stream back.
6. FPS stays playable (check `/maxi perf`).
