# Decay path – visual style guide (overhaul)

Dark organic fantasy: a supernatural force that eats and transforms living matter. Not poison magic, not neon. Minecraft
pixel language (16 px per block, crisp pixels), painted materials, layered and controlled effects.

## Concept development (original identity; the references below are mood, not blueprints)
Three directions, judged on silhouette, proportion, material, readability at play distance, and distinctness from the
other Maxi paths (Life/Nature = living green wood and blossoms, Bone = ivory and spectral turquoise, Light = gold).

| | A. Blight Grove | B. Fungal Bloom | C. Ashen Rot |
|---|---|---|---|
| Idea | corrupted wood and roots, moss, a green core inside | sick flesh overgrown by fungus clusters, spores | living matter burned black from inside: charred masses split by glowing fissures, flaking away |
| Silhouette | strong (branches, roots, claws) | soft, lumpy; reads as blobs at distance | jagged, eroded, stepped edges; clear dark shapes |
| Material | bark + moss + glow core | pale skin + yellow caps + red wounds | matte char + rot brown + fissure light |
| Readability | good, but wood/moss sits next to the Life path's druid roots and trees | caps and spores turn into confetti, mushrooms read cute in Minecraft | best: dark mass vs. thin bright fissures reads at any distance and in any light |
| Effects needed | glow core, moss | many spore particles (cost, noise) | the shader does the work (fissure beat, dissolve, flaking) — few particles |
| Verdict | strong but blurs the path's identity | weakest | **chosen** |

**Chosen: C, Ashen Rot**, refined with two borrowed rules: the *silhouette language* of A (root, claw and branch shapes,
but charred black, never living brown) and *sparse fungal accents* of B (pale bulbs only on long-lived pieces, at most a
tenth of a model, never as particles).

### Visual rules for every Decay asset
1. **Dark mass, thin light.** Bodies are matte char/rot (`#0B0F08`–`#3E2B1C`); light lives only in fissures, veins, eyes
   and cores (under 15 %), pulsing with the heartbeat. No bright green surfaces, no green ground.
2. **Eroded silhouettes.** Edges step down and break off; nothing is a clean box. Shapes taper and split like burnt roots.
3. **It dissolves, it does not explode.** Ends use the shader's dissolve with a sickly edge; flakes peel off in one
   direction. Particles are punctuation (a burst at the impact, spores at rest), not the effect itself.
4. **Motion = pulse, creep, lunge, sag.** Things beat, grow slowly, then lunge; they wither and sag when they end.
5. **Accents in order of scarcity:** fissure green > sickly yellow fungus > raw red (wounds only).

## What the references teach (user, 2026-12-02)
- **Corrupted treant:** silhouettes of dark twisted wood and root, olive/yellow moss in patches on the top surfaces; the
  light lives only in a *core* (green crystal glow in the face/chest seams), everything else stays dark and matte.
- **Fungal creature:** grey-green sick skin, fungal clusters (pale yellow-green bulbs on thin pale stalks) growing out of
  joints and wounds; raw red flesh only where it is torn open (mouth, wounds), never as a general colour.
- **Disintegrating figure:** a black body that dissolves into flakes flying off in one direction, bright green streaks
  running through the cracks, two hot green eyes. Dissolve, not explode.
- **Blighted land:** black/charred ground, twisted black trees, glowing green corruption *in cracks and pools* low on the
  ground, teal-green haze. The glow follows the terrain, it does not float.
- **Toxic skull cloud:** swirling smoke that briefly shapes a skull; bright yellow-green in the core, darker teal at the
  edges; soft volume, not cubes.

## Palette
| Role | Colours |
|---|---|
| Deep moss | `#3F5A2A` `#2C4020` |
| Blackened green / char | `#1C2614` `#121A0E` `#0B0F08` |
| Muted olive (moss highlights) | `#6B6B3A` `#8A8A4A` |
| Rotting brown / wood | `#5A4129` `#3E2B1C` `#2A1D13` |
| Sick skin | `#6E7A62` `#55604C` |
| Raw flesh (wounds only) | `#7A2E28` `#4E1C19` |
| Sickly yellow (fungus, spores) | `#C9B458` `#A08F3C` |
| Pale fungus / bone | `#C8C0A2` `#A39C80` |
| Pale grey (ash, dust) | `#9A9C92` `#707268` |
| Corruption energy (emissive, core → edge) | `#E4FF9A` `#B8F06A` `#7FC93A` `#3E7A2A` |
| Haze (sparingly) | `#4F7F6A` |

## Materials
- **Decomposing wood/root:** rot-brown ramp lit top-left, dark grain lines along the length, black rot at the ends, olive
  moss patches only on upward faces.
- **Rotting flesh / sick skin:** sick-skin ramp with darker blotches; raw flesh only in wound spots.
- **Fungal growth:** pale stalks, sickly-yellow bulbs with a darker underside.
- **Infected stone/ground:** char ramp with *glowing cracks* (emissive mask).
- **Toxic liquid:** dark olive with a few glossy light pixels; the surface glows faintly through the mask.
- **Corruption energy (emissive):** separate `_glow` mask through the Veil shader `maxi:decay/corruption`: veins that
  *pulse* (a beat travelling along them), slow creep noise, dissolve edge in sickly yellow. Under 15 % of a model.
- **Spore cloud / toxic smoke:** mask alpha < 1 in the glow texture = soft volume (dense centre, soft rim).

## Effects
- Layers: solid painted model → pulsing vein mask → a little light → few purposeful particles (spores drift slowly,
  rot chunks tumble and settle, toxic motes rise and fade, flakes peel off in one direction).
- Brightness: the energy colour only in veins, cracks, eyes and cores. No green confetti, no saturated green ground.
- Motion language: pulse (a heartbeat), creep (slow growth with a sudden lunge), wither (contract and sag).
