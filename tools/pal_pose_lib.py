"""One-time port of ClientPoses keyframes (radians, Java ModelPart convention) to a
Bedrock/GeckoLib animation file for PAL. Afterwards the JSON is the source (edit in Blockbench)."""
import json, math, sys

D = math.degrees
def K(*tv): return [(tv[i], tv[i + 1]) for i in range(0, len(tv), 2)]

def keyval(p, k):
    if p <= k[0][0]: return k[0][1]
    for (t0, v0), (t1, v1) in zip(k, k[1:]):
        if p <= t1:
            t = (p - t0) / (t1 - t0); t = t * t * (3 - 2 * t)
            return v0 + (v1 - v0) * t
    return k[-1][1]

def sin(k, phase=0.0):  # sin(age*k + phase) with age in ticks -> molang degrees over anim_time seconds
    s = f"math.sin(q.anim_time*{20 * k * 57.29578:.3f}" + (f"+{D(phase):.2f}" if phase else "") + ")"
    return s
def cos(k): return f"math.cos(q.anim_time*{20 * k * 57.29578:.3f})"

def M(base, *terms):  # molang expr in degrees: base + sum(coef * term)
    s = f"{D(base):.3f}"
    for c, t in terms: s += f" + {D(c):.3f}*{t}"
    return s

def axis_at(a, p):
    if a is None: return "pal.disabled"
    if isinstance(a, str): return a
    if isinstance(a, list): return round(D(keyval(p, a)), 3)
    return round(D(a), 3)

def bone(axes):
    times = {0.0}
    for a in axes:
        if isinstance(a, list): times |= {t for t, _ in a}
    frames = {}
    for t in sorted(times):
        frames[f"{t:.4g}" if t else "0.0"] = {"vector": [axis_at(a, t) for a in axes], "easing": "easeInOutSine"}
    return {"rotation": frames}

def anim(bones, length=1.0, loop="hold_on_last_frame"):
    return {"loop": loop, "animation_length": length, "bones": {n: bone(a) for n, a in bones.items()}}


