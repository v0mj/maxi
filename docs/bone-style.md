# Bone path – visual style guide (overhaul 0.31)

Target: high-end Minecraft fantasy. Minecraft proportions and pixel language (16 px per block, crisp pixels, no blur),
but deliberate silhouettes, painted materials and layered, controlled effects. Ancient, powerful, mysterious, dangerous.

## What the references teach
- **Skeletal wyrm / bone lord (ref 1, 5):** bone reads as bone through *painted* texture, not tint: ivory faces with
  darker grooves, red-brown or charcoal stains in the joints, bevelled ends. Long bones are 2–3 px thick segments with
  knuckles; ribs are thin and curved by stepping cubes, not by hundreds of slivers.
- **Spectral skull swarm (ref 2):** pale lavender-white sprites with a dark interior read clearly against night; the glow
  is in the sprite's edge, not a bloom blob.
- **Magic circles (ref 3):** layered rings at different heights and scales, each ring a painted *texture* (glyph bands,
  dashes, triangles), bright core with a falloff; the circle tilts and stacks to give depth.
- **Armoured giant (ref 4):** strong silhouette from few large forms; each plate has a painted bevel (light top-left,
  dark bottom-right edge) and one emissive accent (turquoise core) to anchor the eye.
- **Glowing deep-sea creature (ref 6):** dark body + *small* emissive dots/edges; the light lives in a mask, the body
  stays dark and readable.

## Palette
| Role | Colours |
|---|---|
| Aged ivory (light → shadow) | `#EFE6CF` `#D8CBA8` `#B8A983` `#8F8062` |
| Natural bone stain | `#7A6248` `#5C4734` |
| Weathered stone | `#7C7A74` `#5E5C57` `#43413D` |
| Dark charcoal | `#2A2724` `#1A1816` |
| Pale gold accent | `#E8C66A` `#B8914A` |
| Spectral energy (core → edge) | `#F2FBFF` `#BFEFF2` `#7FD9D3` |
| Muted turquoise | `#4FB3A9` `#2E7F7A` |
| Cold spectral blue (sparingly) | `#8AB6E8` |

## Materials (how a surface is painted)
- **Bone:** ivory ramp lit from the top-left, 1 px darker groove lines along the length, stain at joints/ends, end caps
  show the porous ring (dark centre).
- **Weathered stone:** grey ramp, chipped corners, a few lichen-free cracks; used for bases and the sentinel plinth.
- **Charcoal:** sockets, cracks, inner rib shadows, rune grooves (unlit).
- **Gold:** bands and rivets only, 1–2 px, bright top pixel.
- **Spectral / rune (emissive):** separate `_glow` texture, black everywhere except the rune strokes and cores, drawn by the
  spectral shader (fresnel rim, scrolling noise, dissolve). Emissive coverage stays small (< 15 % of a model).

## Effects
- Layers, not quantity: (1) the solid textured model, (2) a thin spectral layer (runes, rim), (3) a short light,
  (4) few, purposeful particles: bone shards that tumble and fall, spectral motes that rise, dust on impact.
- Brightness: emissive at most once per asset, bloom only on the core; no full-model glow.
- Distortion only for heavy impacts (pillar eruption, sovereign formation).

## Animation
- Anticipation → action → hold → follow-through. Heavy summons (pillar, prison, sovereign) wind up 6–10 ticks and hold
  the impact pose 4–6 ticks; quick throws (javelin) anticipate 2–3 ticks.
- Every summoned structure has a *form* clip (erupts/assembles with overshoot), a *loop* (subtle breathing/rune pulse)
  and an *end* (cracks, sinks, crumbles into shards).
- Sound and particle events sit on the keyframes, not on timers.
