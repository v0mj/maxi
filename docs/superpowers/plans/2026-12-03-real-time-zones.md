# Time path: real time instead of slowness

User: "i want it to actually affect the time where the ability is, like actual time stop even for arrows etc, not just slowness".

Today `TimeControl` fakes it: Time Stop pins entities that were inside at the cast (NoAI, NoGravity, setPos every tick) while
they still tick (animations, fuses, timers, arrows still collide); arrows that fly in later are not caught; the Time Bubble
(`time_slow`) and Dilation scale velocity and add Slowness.

## The rule
A **time zone** is a sphere (or one entity, for Stasis) with a **rate**: 0 = stopped, 0 < rate < 1 = slow. Inside a zone the
world's own clock runs at that rate: an entity in a stopped zone is **not ticked at all**; in a slow zone it is ticked only on
the ticks its rate allows (rate 0.35 → about every third tick, by an accumulator per entity, so it averages exactly the rate).
That is real time: AI, animations, attack cooldowns, creeper fuses, TNT fuses, potion timers, burning, arrows, tridents,
fireballs, snowballs, items, XP orbs, falling blocks, minecarts, boats: all of them stop or crawl, because their tick does.

## What is in a zone
- `time_stop`: a sphere r = time_stop_radius round the cast point, rate 0, for time_stop_duration_ticks. Every entity inside is
  stopped, also the ones that **enter later** (an arrow shot into the dome stops at its edge and hangs in the air).
  Exempt: the caster. The caster's own projectiles fly for 3 ticks after leaving the hand, then stop where they are (the thrown
  knives picture) and fly on when time resumes. Other players inside are stopped too (see Players).
- `time_slow` (Time Bubble): sphere r = time_slow_radius, rate = time_slow_speed_factor (0.35). Exempt: the caster and their
  projectiles.
- `time_dilation`: sphere r = time_dilation_radius following the caster, rate = time_dilation_speed_factor (0.45). Exempt: caster
  and their projectiles.
- `time_stasis`: one entity, rate 0, for its duration (keeps storing damage as now).
- MirrorBloom statues use `TimeControl.freeze` today: they become one-entity zones (rate 0) the same way; their look stays.
- Drop the old fakes for these: no more NoAI/NoGravity/setPos pinning, no velocity scaling, no Slowness effect from the fields
  (keep the saved-tag thaw code only as long as something still sets those tags; remove it if nothing does).

## Hits while time is stopped
A stopped entity that is hit keeps every hit: damage taken during the stop is **stored** (as Stasis already does, multiplier 1.0
for time_stop, the existing stasis multiplier for stasis) and dealt in one blow when its zone ends; knock-back impulses add up
in its delta movement (it does not tick, so they are not used up) and send it flying when time resumes. Invulnerability frames do
not run down while stopped, which is why the damage is stored instead of applied.

## Block entities
Block entities inside a zone run at the zone's rate too (furnaces, hoppers, brewing stands, spawners, campfires, bells): stopped
in a time stop, slowed in a slow zone. Do it in the level's block-entity ticking (Level.tickBlockEntities / the chunk's
ticker wrapper), keyed by block position. Fluids, fire spread and random ticks stay as they are (scope).

## Players
Server: a player in a stopped zone (not the caster) cannot move: keep the teleport-back each tick (movement is client-driven),
cancel their attacks and item use while stopped. Client: when the local player is inside a stopped zone (from the sync packet), zero
the movement input and block attack/use keys; the camera can still turn. In a slow zone the local player's own movement input is
scaled by the rate (walk slower), and their entity ticks normally (player ticks are client-driven; do not try to skip them).

## Client
- Sync: `Net.TimeZonesS2C` (zone id, centre x y z, radius, rate, end game time, caster entity id, follow entity id or -1, single
  entity id or -1), sent to players within 96 blocks when a zone starts, moves (follow: the client follows the entity itself) and
  ends. Keep a client copy (`client/fx/TimeZonesClient`).
- Entities: skip their client tick the same way (ClientLevel.tickNonPassenger or the entity tick dispatch), with the same rule and
  exemptions, so they do not animate or predict movement (arrows otherwise keep flying on the client).
- Rendering without jitter: an entity whose tick is skipped still has old ≠ new interpolation values from its last real tick.
  For stopped entities render them with partial tick 1 (a mixin on EntityRenderDispatcher.render / the entity renderer call,
  replacing the partial tick for those entities), so limbs, body and position hold perfectly still. For slow entities stretch the
  partial tick over their tick interval: partial' = (ticks since the entity's last real tick + partial) / interval, so slow motion
  is smooth, not stepped.
- Particles inside a stopped zone hang still, inside a slow zone crawl (ParticleEngineMixin already exists: skip Particle.tick by
  the same rule and set xo/yo/zo = x/y/z on a skipped tick so they do not jitter). Exempt the Time path's own FX particles
  (TIME_CRACKLE, TIME_SHARD, and whatever TimeFx spawns) so the dome's own effects still move.

## Code shape
- `paths/time/TimeZones.java` (common): the zone list per level, `rate(Entity)`, `shouldTick(Entity)` with a per-entity accumulator,
  `rate(Level, BlockPos)` for block entities, stored damage per entity, the release at zone end (damage + resume sounds/FX as now).
  Used by the server mixins and (through the client copy) the client mixins.
- Server mixin: ServerLevel.tickNonPassenger (cancel when !shouldTick); passengers follow their vehicle (tickPassenger: skip too).
- Rewrite `TimeControl.freeze` / `slowField` onto zones, keep their signatures if that keeps callers simple. `TimeControl.clear()`
  clears zones on server stop.
- Keep all current visuals of the skills (dome, bubble, gears, stasis crystal, crackle on frozen things, chimes, resume ripple).

## Demos (LightDemo / a TimeDemo like MirrorSkillDemo)
- `/maxi demo show time_stop_arrows`: 3 skeletons at 10–14 blocks shoot at the player; at tick 30 the player casts time_stop; the
  arrows already in flight stop in mid-air, the skeletons freeze mid-draw; a TNT primed 4 blocks away stops its fuse (no
  explosion until time resumes; give it 40 fuse ticks at cast so it goes off right after resume, place it so it does not break
  the stage or set `mobGriefing`-free: use a TNT that deals no block damage, or skip the TNT if that is not clean); the player
  hits two frozen husks a few times (scripted), and when time resumes they fly back with all stored damage at once.
- `/maxi demo show time_slow_arrows`: skeletons shoot through a Time Bubble: arrows crawl through it and speed up again on leaving.
- The existing `time_stop`, `time_slow`, `time_dilation`, `time_stasis` demos still work.

## Done when (the chef checks in game with stills and a film)
1. Arrows shot into a time stop hang still in the air at the dome edge, then fly on when time resumes.
2. Frozen mobs hold perfectly still (no limb wobble, no head turning), stored hits land at resume.
3. Arrows visibly crawl through the Time Bubble and speed up when they leave it.
4. Particles hang still in the dome.
5. `./gradlew build` green; no NoAI/NoGravity left behind on any mob after a zone ends, a chunk unload or a server stop.
