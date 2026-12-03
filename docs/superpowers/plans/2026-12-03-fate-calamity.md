# Verhängnis – Kalamitäten (terrain-dependent misfortunes) – Implementation Plan

> **For agentic workers:** Steps use `- [ ]`. [AGENT] = maxi-coder / maxi-coder-xhigh, [CHEF] = main session (Blockbench, game).

**Goal:** The plain misfortunes of the Fate path (slipping, arrow, block, lightning) become absurd, cinematic **calamities** chosen by the **terrain** around the victim: a tiny voxel plane crashes into them, a tree falls on them, icicles drop one by one, their heart gives out, a shipping container falls from the sky. On top of that, attacks on the Fate walker **almost hit** and go wrong.

**Architecture:** `Calamity.java` (paths/fate) scans the terrain around the victim (`Terrain` record), picks a manifestation for the tier from a weighted table whose entries have terrain conditions, and plays it. Every visible object is a `CalamityEntity` (GeckoLib, not living, no save): kind + synced start/end/progress, moved by the server, drawn by `CalamityRenderer` from `geo/calamity_<model>.geo.json`. `Fate.misfortunes` calls `Calamity.strike(owner, victim, tier)` instead of the old slip/arrow/block/lightning. `Distortion.java` holds the near-miss rules.

**Binding rules:** nothing destroys or places blocks for good (objects are entities; a "collapsing" block is a copy, the real one stays). PvP halving like the rest of Fate. Every manifestation: own vanilla sounds + particles (juice), a short readable wind-up (shadow, creak, dot in the sky) so it reads as an accident that is coming. Damage numbers in Config `FATE` map. The victim is always the pursuer, never the caster.

---

## Models [CHEF] (Blockbench, generator `tools/gen_calamity_models.js`)
Path: `geo/calamity_<m>.geo.json`, `animations/calamity_<m>.animation.json`, `textures/entity/calamity_<m>.png`. Every model has the clip `idle` (loop). Origin at the model's centre of mass, facing -z (north) = direction of travel.

| model | what | bones / clips |
|---|---|---|
| plane | tiny propeller plane, ~12 px long | `propeller` spins in `idle` |
| meteor | burning rock, ~8 px | `rock` tumbles in `idle` |
| container | shipping container 32×12×12 px, red corrugated | – |
| nail | 1×4 px nail with head | – |
| icicle | 3×10 px pointed icicle | – |
| shard | glass shard 1×4×3 px | – |
| beam | iron I-beam 32 px | – |
| boulder | rough rock 12 px | `rock` tumbles |
| trunk | oak trunk 4×4×40 px with a few leaf cubes at the top | – |
| gear | cog 8 px | `gear` spins |
| leaf | single leaf 3×1×2 px | – |
| wave | water wall 48 px wide, 24 px high, curled top | `idle` ripples |
| tornado | funnel of stacked rings, 40 px | rings spin at different speeds |
| heart | voxel heart 6 px | `idle` beats, clip `burst` (cracks apart) |

## Manifestations (Calamity.java) – terrain conditions and tier
`Terrain` = scan within 12 blocks of the victim once per strike: `sky` (open sky above the victim), `roof` (solid block 3–12 above: cave/building), `logs` (a log column with leaves on top, nearest one), `leaves` (count), `cold` (cold biome or snow/ice/powder snow near), `water` (water block within 16 or raining or ocean/river biome), `glass` (glass/panes near), `machine` (piston/observer/dispenser/hopper/minecart/rail/redstone lamp near), `built` (planks/stone bricks/bricks/concrete count), `cave` (no sky + stone around), `biome`.

| tier | id | condition | what happens |
|---|---|---|---|
| I | nail | on ground | a nail model pops up under the foot; stop + small pierce damage, `ANVIL_LAND` tiny pitch high |
| I | wrong_step | victim jumping | the ground "shifts": knocked down, slowness |
| I | slip | – | existing slip |
| II | glass_rain | any (weight ×3 if `glass`) | 8–14 shards appear 5 above, fall one by one, tiny damage each, glass break sounds |
| II | icicles | `cold` or `roof` | 4–6 icicles form above, fall one after another (0.4 s apart), `GLASS_BREAK` + snow particles |
| II | leaf_guillotine | `leaves` ≥ 6 | vortex of leaf models round the victim, they cut in faster and faster: damage ticks, red flash particles |
| III | falling_timber | `logs` | creak (`WOOD_BREAK` low, repeated), a trunk model rises out of the real tree's spot and falls flat across the victim, sweep damage + knockback |
| III | structural_failure | `roof` (beam if `built`, boulder if `cave`) / else boulder from 20 up | shadow ring on the ground 1 s first (it can be dodged), then it drops |
| III | mechanical_failure | `machine` | the machine sparks, 3–5 gears fly out at the victim |
| III | heart_failure | living victim, rare | heartbeat sound slowing down, heart model in front of the chest beats, stalls, bursts (red particles), heavy damage; a player victim also gets darkness |
| IV | plane_crash | `sky` | a dot far away (40 blocks, at 25 up), the plane flies in fast and crashes into the victim: explosion particles + sound (no block damage), fire particles, debris |
| IV | meteor | `sky` | a dot high up grows, burning trail, impact crater dust ring, flame |
| IV | container | `sky` and (`built` or flat land) | only a growing shadow, then the container slams down |
| IV | flash_flood | `water` | a wave model rushes in from the nearest water side, sweeps the victim away (strong push, drowning sound, splash particles, debris boulders in it) |
| IV | tornado | plains/desert/savanna/badlands or flat open land | funnel forms round the victim, debris (boulder, trunk, leaf, gear models) orbits, then flings inward; victim lifted and dropped |
| IV | cave_in | `cave` | several boulders from the ceiling, dust |
| – | chain | after any manifestation | 30 %: one smaller manifestation follows 1 s later (another victim nearby if there is one) |

Fallback per tier if nothing fits: I slip, II glass_rain, III structural_failure (boulder from above), IV meteor.

## Probability distortion (Distortion.java), passive for every Fate walker (stronger with `fate_p_luck`)
- [ ] **Near Miss**: a projectile aimed at the walker bends in its last 3 blocks and misses by exactly one block; if it then hits a block or entity near the walker, debris (block particles + one small boulder/shard model) flies back at the shooter for small damage. Base 15 %, with fate_p_luck 40 %.
- [ ] **Miscalculation**: a melee hit on the walker misses (damage cancelled, `PLAYER_ATTACK_NODAMAGE`, the attacker stumbles). Base 8 %, fate_p_luck 20 %.
- [ ] **Wrong Step / False Safety**: a pursuer with Unglück ≥ tier I that jumps or lands may trigger `wrong_step` (in the table above).

---

### Task A [AGENT, maxi-coder-xhigh]: Calamity core + entity
- [ ] `CalamityEntity` (paths/fate) GeckoLib entity, register in ModEntities (`calamity`), synced: kind (byte), model (byte), start Vec3, end Vec3, start/end tick, yaw/pitch, scale. Server moves it along its path (lerp/arc/fall per kind), discards itself at the end. No save. Renderer `CalamityRenderer` (GeoEntityRenderer, rotation in `preRender` like HolyRenderer AEGIS: GeckoLib does not rotate non-living entities), model/texture/animation by model name, `idle` clip.
- [ ] Shadow marker: a flat dark circle on the ground for the drop kinds (render a quad in CalamityRenderer when kind = SHADOW, size grows with progress; or vanilla `SQUID_INK`/`ASH` particles in a ring if simpler).
- [ ] `Calamity.java`: `Terrain scan(ServerLevel, LivingEntity)`, the table above as a list of entries `(id, tier, weight, Predicate<Terrain>, BiConsumer<Ctx>)`, `strike(owner, victim, tier)`, chain reaction, fallbacks. All manifestations of the table.
- [ ] `Fate.misfortunes`: replace slip/arrow/block/lightning calls with `Calamity.strike(...)`; keep the timers/chances that are there. `FateSkills.burden` → a tier III calamity on the target; `stray` keeps arrows; `inevitable` (mastery): anyone who reaches 100 gets a tier IV calamity.
- [ ] `/maxi demo show fate_calamity_<id>` in LightDemo forces one manifestation on the middle foe (and the right terrain: for flood place nothing, just force it). Lang lines only if a message is shown.
- [ ] Config values in `FATE` map: damage per manifestation, chain chance. Build green, report the list of ids and the demo names.

### Task B [AGENT, maxi-coder]: Distortion
- [ ] `Distortion.java` with the three rules above, hooked into the existing projectile/hurt hooks (`Fate.luck`, ServerEvents). Replace the old 10 % projectile miss of fate_p_luck. Config values. Build green, report.

### Task C [CHEF]: models (table above), then check every manifestation in game with stills, showcase update, film, send.

---

## Round 2 (user: "every calamity a sick cutscene and real new models")
User decision: cutscenes only for tier III + IV calamities; tier I + II get a short camera punch (shake/FOV kick) only.

### Task D [AGENT, maxi-coder-xhigh]: Calamity cutscenes
- Server: when a tier III/IV manifestation starts, send `CalamityCutsceneS2C(id, victimId, entityIds..., anchor positions, ticks)` to the Fate walker who owns it (not while possessing; not if a cutscene for this walker is still running; never to other players). Tier I/II: `CalamityPunchS2C(strength)`.
- Client `client/fate/CalamityCutscene.java`: a camera director (like client/Cutscene.java + CameraMixin, RipClient's cutscene) with one shot list per manifestation: establishing shot, the wind-up (shadow / dot in the sky / creaking tree / slowing heartbeat), tracking the object, impact (shake, FOV punch, brief white/red flash via Veil post or a HUD overlay), aftermath; then a smooth blend back to the player camera. HUD hidden, player input ignored for the camera only (the player can still be hit). Camera never inside blocks (clip back like the vanilla third-person camera).
- `/maxi demo show fate_calamity_<id>` plays the cutscene too (the demo player is the owner).

### Task E [CHEF]: real models
Rebuild the big calamity models with far more detail (same names, bones and clips as before, so the code does not change): plane, meteor, container, trunk, beam, boulder, gear, heart, wave, tornado. Small ones (nail, icicle, shard, leaf) stay.
