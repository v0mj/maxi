# Life path – visual style guide (rework, plan `docs/superpowers/plans/2026-12-03-life-rework.md`)

Target: same bar as Bone and Time. Minecraft proportions and pixel language (16 px per block, crisp pixels, no blur),
deliberate silhouettes, painted materials, layered and controlled effects. Ancient, mighty, alive; a strong healer.
Nothing about Life is gold: Earth, Fate and Light own gold. Life is **spring-green light in old wood**.

## Feel
- **Old growth, not garden.** Gnarled bark with deep grooves, root flares that grip the ground, moss in the shadows,
  leaves in layered clumps (not single flat slabs). Blossoms are rare accents, pale and small.
- **It grows, it never pops.** Everything rises out of the ground or the hand, unfurls, settles; at the end it withers,
  sheds and sinks back. Living things sway with overlap (crown lags the trunk).
- **The light is sap.** Glow lives inside the wood: veins and knots that pulse slowly, a heart-wood core, pollen in the
  air. The bark itself stays dark and readable.

## Palette
| Role | Colours |
|---|---|
| Old bark (light → shadow) | `#8A6A4A` `#6B5038` `#4E3A28` `#33261A` |
| Bark groove / deep shadow | `#22190F` |
| Heartwood (cut ends, inner) | `#C9A878` `#A88658` |
| Moss | `#7FA048` `#5E7F34` `#3F5A24` |
| Leaves (light → shadow) | `#A6D45A` `#7DB040` `#58872E` `#3A5E1F` |
| Blossom (sparingly) | `#FFF4F8` `#F6D6E4` `#E3A9C4` |
| Grey stone (bases only) | `#7C7A74` `#5E5C57` |
| Sap glow (core → edge) | `#F2FFE8` `#C8FF9A` `#7DEB4A` `#3FAE3A` |
| Withered (end clips) | `#8C8468` `#6A6450` |

Sap glow is green to white-green. No yellow-gold, no orange. Point lights: `(0.55, 1.0, 0.5)` and fading.

## Materials (how a surface is painted)
- **Bark:** ramp lit from the top-left; vertical 1 px grooves in `#22190F` that wander (step 1 px every 2–3 rows);
  knots as 2×2 dark rings; lighter ridges between grooves. Bottom 2–3 px of trunks and roots get a soil stain.
- **Root:** like bark but smoother, fewer grooves, lighter top edge; tips taper to 1 px.
- **Cut end / heartwood:** rings, dark centre pith, bark rim.
- **Moss:** only in shadowed sides and crotches, 1–2 px speckle edge into the bark.
- **Leaves:** clumps with 3 tones and a dark underside; leaf-shaped notches on the silhouette edge of the clump
  (dark pixels at corners), a few lighter leaf tips on top.
- **Blossom:** 2×2 / 3×3 pale flowers with a darker pink centre, scattered, never covering a face.
- **As built (`gen_life_painted.js`):** no dither, colours blended between palette stops with smooth world-space noise;
  extra materials `thorn`, `bloom`, `sap`, `moss`, `pod`, `soil` by cube-name prefix; `_h_` = husk (no moss, no cut-end rings).
- **Sap (emissive):** separate `_glow` texture, black except vein strokes (1 px, branching, following the grain), knot
  cores and the heart. Alpha 255 = steady vein, alpha 128 = soft pollen haze. Coverage < 15 % of a model.

## Effects
- Layers, not quantity: (1) solid painted model, (2) sap veins in the mask via `maxi:life/sap` (flow along the vein,
  slow pulse, grow-in from below, wither out from the tips), (3) a short green light, (4) few purposeful particles:
  leaves that tumble, petals that drift, pollen that rises, splinters on impact.
- Bloom only on the heart and vein cores. No full-model glow, no green fog blob.
- Heals read as warm upward motion (pollen rising, a soft pulse), damage as snapping wood and splinters.

## Sound (layered vanilla, `sounds.json`)
- `life.grow`: rooted dirt + wood + hanging roots, low pitch – something big pushing out of the ground.
- `life.bloom`: cherry + azalea leaves, high pitch – unfurling, soft.
- `life.heal`: berry pick + soft leaf layers – warm, short.
- `life.snap`: wood break + bamboo + sweet berry bush – thorns and wood cracking.
No amethyst, no bells, no beacon.

## Animation
- Anticipation → action → hold → follow-through. Big growths (tree, giant, wall, cocoon) wind up 6–10 ticks (ground
  bulges, roots crack out) then rise with overshoot and settle; small ones (seed, thorns) 2–3 ticks.
- Every model: **grow** (rises/unfurls with overshoot), **idle** (sway with overlap, sap pulse), **wither** (leaves
  shed, colour drains, sinks or crumbles into splinters).
- Sound and particle events sit on keyframes, not on timers.
