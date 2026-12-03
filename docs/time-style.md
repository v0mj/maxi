# Time path – visual style guide: BROKEN TIME

Chosen 2026-12-03 (over "Cosmic Orrery" and "River of Time"). Replaces the gold clockwork look; gameplay unchanged.


**Fantasy:** the caster breaks the moment. Time is a pane of glass over the world: it cracks, splinters, hangs still, flies back together.

| Role | Colours |
|---|---|
| Ink (dark masses, crack cores) | `#0B0A1A` `#161433` |
| Ultramarine (main glow) | `#2B3BFF` `#4F6BFF` |
| Periwinkle (edges) | `#8FA8FF` `#C2CEFF` |
| White (hot core, flashes) | `#F2F5FF` |

Rules:
1. **Glass, not metal.** Every shape is a flat angular shard, a crack line or a faceted pane. Nothing round, nothing mechanical.
2. **Cracks carry the light.** Masses are ink and near-transparent glass; ultramarine/white light only in cracks and shard edges (< 20 % of the surface).
3. **Still, then snap.** Shards hang perfectly still or drift very slowly; changes happen in 2–3 ticks (crack spreads, shatter, reassemble).
4. **Chromatic edge.** Shard edges split slightly into a blue and a red fringe (shader), the signature that this is "wrong time".
5. **Distinct.** Never gold (Light), never turquoise (Bone), never ice-cyan `0x8FE8FF` (Alchemy frost).

Per kind (the model file name is the new `TimeFxEntity.MODEL` entry):

| Kind(s) | Old | New model | Look |
|---|---|---|---|
| SLOW, DILATION, DOME | bubble | `time_pane_dome` | faceted glass dome of triangular panes, fine crack web, slow shimmer |
| STOP | clock | `time_shatter_star` | huge radial crack star hanging in the air above the caster, 12–16 shards frozen mid-burst around it |
| STASIS | stasis | `time_prism` | target encased in 5–7 tall angular glass prisms leaning inward |
| GEARS (Accelerate scroll) | gears | `time_streak` | fan of thin shards stretched into motion streaks, pointing one way |
| REWIND, AGE | hourglass | `time_reassemble` | spiral of shards flying inward and joining (clip `rewind` plays it backwards) |
| ECHO, HASTE, FORESIGHT | halo | `time_orbit_shards` | 3–5 small shards orbiting at chest height, one afterimage pane behind |
| RIFT | rift | `time_crack` | tall jagged vertical crack in the air, white core, ultramarine edges, dark inside |

Bone-name prefixes in the new models (read by the renderer): `glass*` = translucent pane (base pass), `crack*` = emissive crack (glow + bloom), `ink*` = opaque dark core.
