# Perf profiler and lag findings

Dev tool to measure lag in combat (server tick, particles, packets, client frames) and the Light path findings.
Written for the dev client (`run/`); it needs operator rights like every `/maxi` command.

## Commands

| Command | What it does |
| --- | --- |
| `/maxi perf start [label]` | starts recording on the server and, through a small S2C payload (`maxi:perf`), on every client. `label` (one word) is added to the file names. |
| `/maxi perf stop` | stops, writes `run/perf/<stamp>[-label].txt` (server) and `run/perf/<stamp>[-label]-client.txt` (client; written by each client into its own game dir). |
| `/maxi perf status` | whether it runs. |

`<stamp>` is `yyyyMMdd-HHmmss`. A run still going when the server stops (or the client disconnects) is stopped and written then.
From a script: put the lines `/maxi perf start before_avatar` and later `/maxi perf stop` into `run/maxi_dev.txt` (DevHook runs them as the player with full rights).

Off, the cost is one static boolean read in two mixins and in the `ClientPerf.begin()` calls.

## What is recorded

Server (`com.maxi.perf.Perf`, mixins `ServerLevelPerfMixin` and `ServerCommonPacketListenerPerfMixin`):

* **tick ms** per server tick (`START_SERVER_TICK` to the end of the last `END_SERVER_TICK` callback): avg / p50 / p95 / p99 / max, ticks over 50 ms.
* **entity tick ms**: time in `ServerLevel#tickNonPassenger`, all entity types, and the part that is `maxi:*` entities. Per entity type: peak count ticking in one tick, average count, total ms, microseconds per tick, worst single-tick sum.
* **end callbacks ms**: the default phase of `END_SERVER_TICK`. That is Maxi's `ServerEvents` (Scheduler tasks like the blade blows landing, `MagicServer.tickPlayer`, Minions, Decay, Alchemy) plus other mods' callbacks.
* **particles**: particle packets delivered per tick (one per player in range per `sendParticles`) and the particle count they carry (count 0 counts as 1), by particle type. This counts ALL particle packets of the server (vanilla types as well): a mixin per Maxi call site is not possible, but Maxi's own code is nearly the only sender in the test scenes. The split `maxi:*` / other is printed.
* **network**: custom payloads per tick in namespace `maxi` (this includes `maxi:holy_fx` etc., the oωo particle systems of LightFx/NatureFx/BloodFx/TimeFx), other custom payloads, all packets per tick (every type, per player), top payload ids and packet classes.
* **worst 10 ticks**: for each: ms, entity ms (of which Maxi), end callback ms, particle packets, particles, Maxi payloads, packets, entities ticked and the Maxi entity types ticking with their counts and ms.
* JVM: GC runs and GC time during the run, heap.

Client (`com.maxi.client.perf.ClientPerf`):

* **frame time** (gap between two `WorldRenderEvents.START`, vsync waits included): avg / p50 / p95 / p99 / max, average fps, frames over 33 / 50 / 100 ms.
* **client tick ms** (`START_CLIENT_TICK` to `END_CLIENT_TICK`).
* once per client tick: vanilla `ParticleEngine` particle count, Quasar particles and emitters (Veil, capped at 10000), Veil lights (all / visible), client entities, Maxi entities and their peak per type.
* **Maxi sections** (CPU time only, no GPU time): `HolyRenderer.render`, `LightHammerRenderer.renderByItem`, `LightBodyLayer.render`, `PlayerRigRenderer.render`, `ScytheTrail.renderWorld` (render sections, summed per frame) and `HolyFxClient.tick`, `WeaponSwing.tick + WeaponShow.tick`, `ClientMagic.tick` (tick sections). Add your own with `long t = ClientPerf.begin(); ... ClientPerf.end("name", t);` (render) or `ClientPerf.endTick("name", t)` (tick).
* **worst 10 frames** with the particle / Quasar / light / entity counts at that moment.
* In singleplayer the server tick runs on its own thread but shares the machine; a client frame spike can come from either side, read both files.

If the report says `entities ticked per tick: avg 0.00` or `all packets per tick ... avg 0.00` a mixin did not apply (look for a Mixin warning in `run/logs/latest.log`); the injections are `require = 0` so the game still starts.

## How to measure before / after (Light)

Real demo names (`com.maxi.paths.light.LightDemo`): `/maxi demo light` (the whole show: leap, consecrate, throw, judgement, bastion, avatar, combo, about 35 s), `/maxi demo m1` (the three-cut blade combo at ground level), and `/maxi demo show <what>` with `<what>` one of
`m1`, `light_leap`, `light_consecrate`, `light_throw`, `light_judgement`, `light_bastion`, `light_avatar` (casts the awakening, then a three-cut combo after 60 ticks: rain of light for 15 s, a beam per cut, body glow; the heaviest scene), `light_angelfall`, `light_aegis` (foes shoot arrows at you), plus `reset` and `cleanup`. The stage is a deepslate platform at y=200 with five husks.

Recipe, per scene, same window size and settings (particles "All") before and after:

1. `/maxi demo show light_avatar` once to warm up (shaders, JIT), wait until it is over.
2. `/maxi perf start before_avatar`
3. `/maxi demo show light_avatar`, wait about 22 s (the rain of light lasts 15 s, the combo is at 3 s).
4. `/maxi perf stop`
5. After the change repeat with label `after_avatar`. Compare `run/perf/*before_avatar*.txt` against `*after_avatar*.txt`:
   server `tick` p95 / max and `maxi` entity ms, particle and payload peaks; client `frame` p95 / p99 / max, Quasar particles, lights, section ms.

Scenes worth comparing: `light_avatar` (all effects at once), `light_consecrate` + `light_bastion` (big models and lights), `m1` (blade hits and impacts; short, so start the profiler right before it and stop after 6 s), `light_judgement`.
Also useful: `F3` shows Veil's `Lights: visible / all`.

## Light findings

### Fixed (same look, same gameplay)

1. **Per-frame scans of all entities.** `LightBodyLayer.awakened()` (every player render) and `LightHammerRenderer.avatar()` (every hammer draw, twice per frame plus preRender) each looped over `level.entitiesForRendering()` to find the owner's `HolyEntity.AWAKEN`. Now `HolyFxClient.awakened(id)` answers from a set rebuilt once per client tick (`HolyFxClient.tick0`). The only difference is that the body glow can start up to one client tick (50 ms) after the entity arrived.
2. **`Paladin.beam` search box** (`Paladin.java:310`): `Targeting.around` searched a cube of 27 blocks round the beam's middle (`getEntitiesOfClass`) on every blade cut in the awakening, to find targets within 1.1 blocks of a line. New `Targeting.around(owner, c, r, box)` keeps the exact same predicate (same targets) but searches only the beam's bounding box (inflated by 1.2): up to 170 times less volume for a beam that runs along an axis.
3. **Light flash churn** (`HolyFxClient.flash`): past `MAX_FLASHES` (10) every new flash freed the oldest Veil point light and created a new one (a beam makes 30 flashes in one tick: 30 creates and 20 frees). Now the oldest light is moved and re-coloured and becomes the new flash: identical picture, no native free/add.
4. **Quasar load shedding** (`HolyFxClient.emit`, `MAX_QUASAR_LIVE = 2500`): no new Quasar emitter is started while more than 2500 Quasar particles are alive. Every live particle with `should_collide` costs a block-collision query, an entity query and a light lookup per tick (see proposal A); Veil only stops at 10000. Below 2500 nothing changes. This is the one change that can thin the look in the heaviest scene (avatar rain); tune or remove the constant after measuring (`Quasar particles` in the client report). All paths share `emit`, so Blood/Nature/Time profit as well.
5. `emit()` no longer builds a `ResourceLocation` per call (cached per id).

### Hotspots not changed (proposals)

**A. Quasar particles per impact, `HolyFxClient.impact` (line 71) with `holy_sparks.json` (28 particles) and `holy_dust.json` (18 particles, drawn `3 + size*2` times).**
One tiny impact (blade hit, size 0.15) starts about 5 emitters, about 83 Quasar particles; both emitters have `"should_collide": true`: Veil's `QuasarParticle.move` does a block-collision sweep AND `level.getEntities(null, box)` per particle per tick until it hits something, plus a light lookup per tick and a Molang runtime per particle on creation. The cap `EMITS_PER_TICK = 10` bounds emitters, not particles: the avatar rain asks for about 3 impacts per tick and reaches about 4000 live particles (about 166 new per tick x 25 ticks). Proposal: (1) for `size < 0.3` use a light variant without collision and with a third of the count (`holy_sparks_small`, `holy_dust_small`: the thin streaks of the rain and the beam do not need 82 particles each); (2) or set `should_collide` to false in `holy_dust.json` (it floats up, `gravity -0.03`) and keep it on for the sparks. Changes the look a little, so left to you.

**B. One packet per impact point, server `Paladin.java:316` (`beam`: one `LightFx.impact` every 0.8 blocks, up to 30 oωo payloads per blade cut in the awakening), `:289` (`lightBolt`: 4 impacts x 3 frames x 3 bolts per 12 ticks), `:161` (`leap`: one per 1.5 blocks).**
On the client the particle cap lets only the first 2 impacts of a tick make particles (the rest are dropped, they still make a flash light), so most of the 30 payloads are wasted bandwidth and handler work. Proposal: a `LightFx.Streak(from, to)` system (one payload, the client spreads the points itself, like `Net.BeamS2C`).

**C. Veil light radii, `HolyRenderer.lightRadius` (line 84).** Judgement 8 + 3 x size (about 18 blocks), consecrate and bastion 4 + 1.5 x size (13 and 11.5), avatar 9, awakening 8, plus up to 10 flashes of about 4.5 blocks. Each Veil point light is a deferred lighting pass over every pixel it covers, so fill rate (GPU) grows with radius squared and with the number of effects alive at once. Not visible in CPU sections; look at `Lights visible/all` and the frame time of `light_consecrate` + `light_bastion`. Proposal: shorter radii for the ground effects (consecrate, bastion, cracks) once measured.

**D. Big GeckoLib models drawn twice (glow + bloom), `HolyRenderer.java:43,45`.** `holy_consecrate` 312 cubes, `holy_cracks` 225, `holy_bastion` 201, `holy_judgement` 135, `holy_awaken` 98: with both passes about 1000 cubes (24000 vertices built on the CPU) per frame for consecrate + cracks alone. (GeckoLib already skips the second animation pass, `GeoModel.handleAnimations` returns early for the same frame.) Proposal: merge cubes in Blockbench (cracks and consecrate are rune rings, many small cubes) or bake those two to a quad mesh; the lead owns Blockbench. `LightBodyLayer` draws the whole player model twice more while the awakening runs.

**E. Entity tracking, `ModEntities.java:39`:** `HolyEntity` has `clientTrackingRange(10)` (160 blocks) and `updateInterval(1)`; on a server with several players every effect entity is sent to everyone within 160 blocks, `follow` effects (bastion, awakening, aegis) every tick. A range of 6 to 8 would cover what is visible. Changes what far players see, so not done.

**F. Per-tick motion packets, `Paladin.java:438-442` (bastion):** `setDeltaMovement` + `hurtMarked = true` on every foe in the dome every tick (a velocity packet each). Part of the push-back feel, not changed.

**G. Per-tick queries, `Paladin.java:452` (aegis: `getEntitiesOfClass(Projectile, inflate(4))` every tick for 120 ticks) and `:423/438` (judgement, bastion `Targeting.around` every tick).** Small boxes; throttling them would delay the deflection, so not changed.

**H. Smaller things.** `ScytheTrail.draw` (`ScytheTrail.java:112-135`) allocates about 300 small arrays and a `Sample[]` per trail per frame during a cut (one `float[]` buffer reused would fix it; GC pressure only). `PlayerRigRenderer.java:87` allocates 3 objects per tracked bone (12 bones) per rigged player per frame. `ScytheTrail.STYLE` (line 48) and the three UUID maps `SWING_READY`, `COMBO`, `COMBO_AT` in `Paladin.java:84-86` are never cleaned (a few entries per player, harmless). Five scans of `entitiesForRendering()` per client tick besides the new one: `BloodFxClient:27`, `BoneTrailClient:43`, `OvergrowthClient:32`, `RipClient:57`, `WeaponShow:117`: cheap, but with 500 entities in a fight that is 2500 iterations per tick; one shared per-tick list would do. `SpellDamage.hurt` looks up the damage type registry per hit.

### What the profile should show

If frames spike while the server tick stays under 50 ms, look at the client file first: Quasar particles (A), lights (C), `HolyRenderer.render` ms (D), `PlayerRigRenderer.render` ms. If the server tick spikes, look at `entity ticks` for `maxi:holy` (Paladin.tickEffect) and at `end callbacks` (Scheduler tasks: blade blows landing).
