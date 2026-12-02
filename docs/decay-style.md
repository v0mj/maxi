# Decay path – visual style guide: THE ART OF INEVITABLE DEATH

Decay is a death sentence. The caster condemns a creature; the curse marks it, spreads through it, binds it, and the
caster decides the moment of its execution. The player must believe the enemy has already lost; it just has not died yet.
(Supersedes the earlier green "Ashen Rot" direction; its shader, particle and model pipeline is reused, not its look.)

## Checkpoint 1 – three concepts

| | A. The Verdict | B. The Withering Hands | C. Blood Vein Blight |
|---|---|---|---|
| Idea | a brand of judgement burned into the victim; charcoal cracks leak crimson light; executions by a spectral executioner's blade | bruised-purple spectral hands and tendrils cling to the victim and drag it down; more hands per stage | crimson veins spread over ground and bodies, pooling and bursting |
| Silhouettes | a deliberate angular brand; long vertical blade; branching cracks | many hands (busy, soft) | flat vein networks on the ground |
| Palette | charcoal, blood crimson, bone, a little bruise purple | bruise purple, ash, pale highlights | saturated crimson |
| Readability | high: one mark, one blade, dark vs. thin crimson light | medium: hands blur together at distance | high, but… |
| Distinct in Maxi | yes (Bone = ivory/turquoise, Blood = bright liquid red) | close to Bone's spectral hands and Life's root grip | **collides with the Blood path** (red liquid magic) |
| Effect cost | shader does the work (pulse, dissolve), few particles | many animated pieces | big decals |
| Verdict | **chosen** | borrow one rule | borrow one rule |

**Chosen: A, The Verdict.** It carries the fantasy directly: a mark you cannot remove, a sentence that is carried out.
Borrowed: from B the *restraints* (thin bruise-dark tendrils binding the victim, only in Stage III), from C the *crack
language* (crimson light under cracked, charred skin; never liquid, never pools, so it never reads as the Blood path).

## Palette
| Role | Colours |
|---|---|
| Near-black charcoal | `#0D0B0B` `#1A1515` `#2A2222` |
| Ash grey | `#5E5A58` `#8A8582` |
| Blood crimson (emissive, core → edge) | `#FFD2B8` `#FF5A3C` `#C21E1E` `#6E0E10` |
| Bone ivory (desaturated) | `#CFC6B2` `#A39A86` `#6E6758` |
| Bruise purple (sparingly) | `#4A2A44` `#2E1A2C` |

## Rules
1. **Darkness first.** Masses are charcoal and ash; crimson only in the brand, cracks, blade edge and eyes (< 15 %).
   Bursts are timed: things smoulder, then flare once at the moment that matters.
2. **The brand is the identity.** One original sigil (a vertical blade through a broken crown of three hooks, closed by a
   notched ring), used on victims, on the execution blade's grip and on the mastery. Not a circle of runes.
3. **Attached, not floating.** Marks sit on the body (chest and back), cracks follow the skin, restraints come from the
   ground into the body.
4. **Hierarchy over quantity.** Particles are punctuation: ash after an execution, embers when the brand flares.
5. **Motion: smoulder, tighten, drop.** A slow heartbeat, restraints pulling taut, the blade hanging still for a beat and
   then falling in two ticks.
6. **No double brightness.** Every emissive part is drawn once through `maxi:decay/corruption` (additive); bloom only on
   the brand's core and the blade's edge, never on overlapping translucent layers.

## Curse stages (Decay thresholds 10 / 35 / 60 / 85, gameplay unchanged)
- **I Marked:** the brand appears on chest and back, small, a slow dim pulse.
- **II Afflicted:** charcoal cracks spread from the brand over the body, crimson light in them; the body darkens.
- **III Consumed:** bruise-dark restraints rise from the ground and bind the body; the brand pulses faster.
- **IV Doomed:** the brand burns bright, a heartbeat is audible near it; the creature is ready to be executed.
- **Execution** (Decompose, deaths in Terminal Decay): the Verdict blade appears above, hangs, drops; crimson flash,
  ash, the brand burns out.
