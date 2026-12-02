# Decay path – visual style guide (overhaul)

Dark organic fantasy: a supernatural force that eats and transforms living matter. Not poison magic, not neon. Minecraft
pixel language (16 px per block, crisp pixels), painted materials, layered and controlled effects.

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
