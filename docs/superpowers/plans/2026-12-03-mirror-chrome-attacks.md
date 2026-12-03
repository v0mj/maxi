# Mirror: chrome-first attacks (rework)

User: "attacks more focused on chrome, where you can see the chrome more". Choice: rework the existing skills, no new ones.
Rule for every attack: **it comes out of your body**. The casting arm turns to liquid chrome first (hand to shoulder), the attack grows
out of it, and the arm turns back. Every attack is big, close and slow enough at its start that the chrome is readable from the
over-the-shoulder camera and in first person. Particles are only spray on top; the attack itself is chrome geometry (GeckoLib
models + the chrome material, `ChromeBuffers`), never just glint particles.

Builds on plan `2026-12-03-mirror-path.md` (chrome API, ChromeBuffers, MirrorBodyLayer, MirrorFormRenderer). The chrome shader
(`chrome.fsh`) belongs to the chef; do not edit it.

## Task A: arm morph (shared by all attacks)
- Server API `MirrorArm.pulse(ServerPlayer p, HumanoidArm arm, int ticks)` (new file in paths/mirror) sends a small S2C
  (`Net.MirrorArmS2C(entity, arm, ticks)`) to the player and everyone tracking them.
- Client (`MirrorBodyClient`): per entity and arm, a pulse with start time and length. `armChrome(p, left, pt)` gives 0..1:
  a form front runs hand → shoulder in 3 ticks, holds, runs back shoulder → hand in the last 5 ticks.
- `MirrorBodyLayer` draws that arm in chrome with the form front (same way as the mastery form front, `ChromeState.form`), in
  third person **and** first person (`MirrorBodyLayer.hand` / `handMask`, the hand mixin already exists). The hand grows ~1.25×
  while chrome (it is liquid, a bit swollen). Works on top of the passive tier masks and without any.
- Juice: a soft liquid sound on start (existing MirrorFx sounds), 3–4 MERCURY_DROP beads falling off the arm.
- Every Mirror active calls it from the arm it uses (main arm unless the skill says otherwise): parry, copy, doubles (both arms),
  shards, wall (both arms, palms down), lance (main arm, for the whole time the lance is out), prison, flow (both arms).

## Task B: Quecksilberklingen (shards) — fan out of the arm
- The 5 blades form **on the forearm** first: they grow out of the chrome arm as a fan in front of the player (~0.6 blocks ahead,
  spread ±35°), hang there 5 ticks (wobbling, stretching), then launch. While hanging they are entities already (so they render
  with the chrome material) but do not move or hit.
- Scale ~2.8 (now 1.9). In flight each leaves MERCURY_DROP beads every tick.
- Ricochet: a small chrome crown (MirrorFormEntity CROWN) at the bounce point; final splash: a bigger crown + splash.

## Task C: Quecksilberlanze — a thick spike out of the arm
- Width: the lance is now as thick as it is long-thin; make it **sx = sy = 2.6** at the hand, tapering is the model's job
  (keep the model, scale only). It starts at the chrome hand (the arm pulse runs the whole time).
- It stays out at full length for 8 ticks after the hit, then runs back into the arm (as now, but slower: 6 ticks).
- At the hit: chrome crown on the target + splash + a short shake.
- While reeling, every 2 ticks a ripple runs along it (liquid bump on the ChromeState, `liquid(0.22 → 0.9)` pulse).

## Task D: Abbild (copy) — the copies are chrome
- Every entity a copy fires (projectiles, fangs, skulls, wind charges, shulker bullets...) is drawn in chrome on the client:
  server sends their ids (`Net.MirrorChromeS2C(int[] ids)`), client keeps a set (dropped when the entity is gone); a client mixin on
  `EntityRenderDispatcher.render` wraps the buffer source in `ChromeBuffers.open(new ChromeState().liquid(0.6f))` for those ids.
- Sprite projectiles (fireballs, small fireballs) get a chrome blob around them: `mirror_blade` droplet model, scale ~1.6,
  without the stretch, drawn in chrome by the same hook.
- Particle-only copies: warden sonic → a chrome lance-like spike that shoots straight out (`MirrorFormEntity` LANCE, short life)
  plus the sonic particles; guardian beam → a chrome lance too; spider web → chrome splash instead of cobweb debris.
- Replace the `TODO mercury_drop` / `TODO mercury_splash` glints in MirrorCopies with `ModParticles.MERCURY_DROP/MERCURY_SPLASH`.

## Task E: Spiegelwand + Spiegelkabinett
- Wall: rises out of a chrome puddle (MirrorFormEntity FLOW puddle at its foot, 10 ticks), liquid amount low when standing
  (`liquid(0.25)`) so it reads as a clean mirror; struck: ripple as now.
- Prison: the panels already rise; the **clones are not visible** in the showcase — find out why (check `MirrorPrison` spawns the
  CLONE pieces, `e.target()` resolves on the client, aux) and fix. Each clone steps out of its panel, punches, sinks back.

## Done when (stills via tools/check.ps1, the chef checks)
- shards: 5 big chrome blades hanging in a fan in front of the player, chrome arm visible (first person and over the shoulder).
- lance: a thick chrome spike from the chrome hand to the target.
- copy blaze: a chrome blob flying, chrome arm.
- wall: clean chrome wall, chrome arms.
- prison: chrome clones visible next to the target.
- `./gradlew build` green.
