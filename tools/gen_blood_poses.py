"""Vampire lord poses for PAL (Java ModelPart convention: arm x -1.57 = straight forward; right arm +z = outward).
One animation per skill id (and per scythe blow), normalised to 1 s (the client scales it to the server's pose ticks).
Writes src/main/resources/assets/maxi/player_animations/blood.json (overwrites it)."""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pal_pose_lib import K, anim


def fx(a, *events):
    a["particle_effects"] = {f"{t:.4g}": {"effect": e, "locator": loc} for t, e, loc in events}
    return a


def neg(k):
    if isinstance(k, list): return [(t, -v) for t, v in k]
    return None if k is None else -k


def pair(x, y, z):
    return {"right_arm": (x, y, z), "left_arm": (x, neg(y), neg(z))}


A = {}
# ---- scythe blows, keyed by hand like a hand-made animation: every channel has its own key times and easings, so
# the body leads, the arms drag behind, the head turns first, and nothing starts or stops at the same moment.
# Phases (normalised 0..1, the client stretches this over the pose ticks): anticipation (slow, eases in), strike
# (very fast, accelerating), follow-through (overshoot, decelerating), settle (soft return toward the guard).
# Values in degrees (Java ModelPart signs: arm x -90 = straight ahead), body position in pixels.
R = 57.2958
def ch(*keys):
    """keys: (t, x, y, z, easing); None leaves an axis to vanilla. Easing applies to the segment ending at that key."""
    out = {}
    for t, x, y, z, e in keys:
        out["0.0" if t == 0 else f"{t:.4g}"] = {"vector": [x if x is not None else "pal.disabled", y if y is not None else "pal.disabled",
                                                           z if z is not None else "pal.disabled"], "easing": e}
    return out

def clip(bones, length=1.0):
    return {"loop": "hold_on_last_frame", "animation_length": length,
            "bones": {n: {k: v for k, v in c.items()} for n, c in bones.items()}}

IN, OUT, SMOOTH, FAST, BACK = "easeInQuad", "easeOutCubic", "easeInOutSine", "easeInQuart", "easeOutBack"

def reap_clip(side):
    """side +1: wind up to the right, reap through to the left (blow 1); -1: the mirror (blow 2)."""
    m = side
    lead, back = ("left_leg", "right_leg") if m > 0 else ("right_leg", "left_leg")
    return clip({
        # the whole body turns: slow wind-up, a whip through the front, overshoot, settle a little back
        "body": {"rotation": ch((0, 0, 0, 0, SMOOTH), (0.28, 0, 88 * m, 0, OUT), (0.36, 0, 96 * m, 0, SMOOTH), (0.46, 0, -10 * m, 0, FAST),
                               (0.6, 0, -82 * m, 0, OUT), (0.75, 0, -70 * m, 0, SMOOTH), (1, 0, -58 * m, 0, SMOOTH)),
                 # drops into the strike, rises out of it
                 "position": ch((0, 0, 0, 0, SMOOTH), (0.3, 0, 0.6, 0, OUT), (0.46, 0, -2.4, 0, FAST), (0.62, 0, -1.6, 0, OUT), (1, 0, -0.4, 0, SMOOTH))},
        # chest leans back while winding up, folds over the blow
        "torso": {"rotation": ch((0, 0, 0, 0, SMOOTH), (0.3, -8, 12 * m, 0, OUT), (0.46, 16, -6 * m, 0, FAST), (0.62, 20, -16 * m, 0, OUT), (1, 8, -6 * m, 0, SMOOTH))},
        # the head looks at the target first and stays on it while the body swings round
        "head": {"rotation": ch((0, 0, 0, 0, SMOOTH), (0.2, -4, -50 * m, 0, OUT), (0.4, 4, -60 * m, 0, SMOOTH), (0.55, 10, 30 * m, 0, OUT), (1, 4, 40 * m, 0, SMOOTH))},
        # hands lift and draw back on the wind-up, drive down and through on the strike, lag on the follow-through
        "right_arm": {"rotation": ch((0, -34, -43, 6, SMOOTH), (0.32, -56, -30 + 14 * m, 14, OUT), (0.46, -36, -48, 2, FAST),
                                    (0.64, -42, -58 - 6 * m, 8, OUT), (1, -36, -46, 6, SMOOTH))},
        "left_arm": {"rotation": ch((0, -40, -9, 0, SMOOTH), (0.32, -62, 4 + 14 * m, -6, OUT), (0.46, -40, -12, 0, FAST),
                                   (0.64, -48, -22 - 6 * m, 4, OUT), (1, -42, -10, 0, SMOOTH))},
        # weight shifts onto the back leg, then a step into the blow with the lead leg
        lead: {"rotation": ch((0, 0, 0, 0, SMOOTH), (0.3, 10, 0, 0, OUT), (0.46, -32, 0, -6 * m, FAST), (0.7, -26, 0, -4 * m, OUT), (1, -14, 0, 0, SMOOTH))},
        back: {"rotation": ch((0, 0, 0, 0, SMOOTH), (0.3, -12, 0, 0, OUT), (0.46, 24, 0, 4 * m, FAST), (0.7, 20, 0, 2 * m, OUT), (1, 10, 0, 0, SMOOTH))},
    })

A["blood_m1_0"] = fx(reap_clip(+1), (0.42, "blood", "right_arm"))
A["blood_m1_1"] = fx(reap_clip(-1), (0.42, "blood", "right_arm"))

# blow 3: rise onto the toes lifting the scythe high behind the head, then crash it down in front (throws the wave)
A["blood_m1_2"] = fx(clip({
    "body": {"position": ch((0, 0, 0, 0, SMOOTH), (0.32, 0, 1.4, 0, OUT), (0.4, 0, 1.6, 0, SMOOTH), (0.5, 0, -3.2, 0, FAST), (0.66, 0, -2.6, 0, OUT), (1, 0, -0.6, 0, SMOOTH)),
             "rotation": ch((0, 0, 0, 0, SMOOTH), (0.34, 0, 18, 0, OUT), (0.5, 0, -6, 0, FAST), (1, 0, 0, 0, SMOOTH))},
    "torso": {"rotation": ch((0, 0, 0, 0, SMOOTH), (0.34, -16, 0, 0, OUT), (0.5, 30, 0, 0, FAST), (0.66, 34, 0, 0, OUT), (1, 12, 0, 0, SMOOTH))},
    "head": {"rotation": ch((0, 0, 0, 0, SMOOTH), (0.3, -20, 0, 0, OUT), (0.5, 12, 0, 0, FAST), (1, 6, 0, 0, SMOOTH))},
    "right_arm": {"rotation": ch((0, -34, -43, 6, SMOOTH), (0.34, -192, -12, 10, OUT), (0.4, -198, -10, 10, SMOOTH), (0.5, -40, -14, 4, FAST),
                                (0.66, -26, -18, 4, OUT), (1, -34, -36, 6, SMOOTH))},
    "left_arm": {"rotation": ch((0, -40, -9, 0, SMOOTH), (0.34, -188, 22, -8, OUT), (0.4, -194, 22, -8, SMOOTH), (0.5, -44, 20, -2, FAST),
                               (0.66, -30, 16, -2, OUT), (1, -40, 2, 0, SMOOTH))},
    "left_leg": {"rotation": ch((0, 0, 0, 0, SMOOTH), (0.34, 6, 0, 0, OUT), (0.5, -36, 0, -4, FAST), (0.7, -30, 0, -2, OUT), (1, -14, 0, 0, SMOOTH))},
    "right_leg": {"rotation": ch((0, 0, 0, 0, SMOOTH), (0.34, -6, 0, 0, OUT), (0.5, 28, 0, 4, FAST), (0.7, 24, 0, 2, OUT), (1, 10, 0, 0, SMOOTH))},
}), (0.5, "blood", "right_arm"), (0.52, "drops", "right_arm"))


# bat swarm: flung forward, arms swept back like wings
A["blood_bats"] = fx(anim({
    **pair(K(0, -0.6, 0.25, 0.9), 0, K(0, 0.3, 0.25, 0.7)),
    "torso": (K(0, 0, 0.25, 0.55), None, None),
    "head": (K(0.25, -0.4), None, None)}),
    (0.1, "mist", "hands"))
# blood drain: a clawed hand reaching for the foe, the other drawn to the chest
A["blood_drain"] = fx(anim({
    "right_arm": (K(0, -1.2, 0.3, -1.65), K(0, 0.2, 0.3, -0.1), 0.05),
    "left_arm": (K(0, -0.4, 0.3, -1.1), K(0, 0, 0.3, 0.7), -0.1),
    "torso": (K(0, 0, 0.3, -0.1), K(0, 0, 0.3, -0.2), None)}),
    (0.35, "drops", "right_arm"))
# blood moon: both arms lifted to the sky, head thrown back
A["blood_moon"] = fx(anim({
    **pair(K(0, -0.4, 0.5, -2.9), 0, K(0, 0.1, 0.5, 0.35)),
    "head": (K(0.3, -0.7), None, None),
    "torso": (K(0.5, -0.15), None, None)}),
    (0.55, "blood", "hands"))
# blood chains: hands thrust at the ground ahead, then yanked back to the hips
A["blood_chains"] = fx(anim({
    **pair(K(0, -1.0, 0.35, -1.5, 0.6, -0.2, 1, -0.1), 0, K(0, 0.2, 0.6, 0.45)),
    "torso": (K(0, 0.1, 0.35, 0.35, 0.6, -0.2), None, None)}),
    (0.35, "drops", "hands"), (0.6, "blood", "hands"))
# night cloak: arms crossed over the chest as the wings fold round
A["blood_cloak"] = fx(anim({
    **pair(K(0, -0.5, 0.4, -1.4), K(0, 0, 0.4, -0.95), K(0, 0.1, 0.4, -0.2)),
    "head": (K(0.4, 0.35), None, None)}),
    (0.35, "mist", "hands"))
# vampire lord: arms flung wide, rising as the wings unfold
A["blood_lord"] = fx(anim({
    **pair(K(0, -0.3, 0.45, -0.5, 1, -0.6), 0, K(0, 0.2, 0.45, 1.5, 1, 1.4)),
    "head": (K(0.45, -0.5), None, None),
    "torso": (K(0.45, -0.2), None, None)}),
    (0.45, "mist", "hands"), (0.5, "blood", "hands"))
# servants of the night: palms raised, beckoning the shadows out of the dark
A["blood_servants"] = fx(anim({
    **pair(K(0, -0.4, 0.4, -1.4, 1, -1.6), K(0, 0, 0.4, 0.5), K(0, 0.1, 0.4, 0.7)),
    "head": (K(0.4, -0.2), None, None)}),
    (0.45, "mist", "hands"))
# blood rain: one hand raised to the cloud, the other open at the side
A["blood_rain"] = fx(anim({
    "right_arm": (K(0, -0.4, 0.45, -3.0), 0, K(0, 0.1, 0.45, 0.25)),
    "left_arm": (K(0, 0, 0.45, -0.4), 0, K(0, -0.1, 0.45, -0.6)),
    "head": (K(0.45, -0.6), None, None)}),
    (0.5, "drops", "right_arm"))


# ---- still frames of the blows for pose checks (/maxi demo show pose_s_<blow>_<n>), only with --stills
if "--stills" in sys.argv:
    import copy
    def at(clip_, t):
        out = {"loop": "hold_on_last_frame", "animation_length": 1.0, "bones": {}}
        for bn, chans in clip_["bones"].items():
            out["bones"][bn] = {}
            for cn, keys in chans.items():
                ks = sorted((float(k), v["vector"]) for k, v in keys.items())
                val = ks[-1][1]
                for (t0, v0), (t1, v1) in zip(ks, ks[1:]):
                    if t0 <= t <= t1:
                        f = (t - t0) / (t1 - t0) if t1 > t0 else 0
                        val = [a0 if isinstance(a0, str) else a0 + (a1 - a0) * f for a0, a1 in zip(v0, v1)]
                        break
                if t < ks[0][0]: val = ks[0][1]
                out["bones"][bn][cn] = {"0.0": {"vector": val}}
        return out
    for name in ("blood_m1_0", "blood_m1_1", "blood_m1_2"):
        for i, t in enumerate((0.32, 0.46, 0.62, 1.0)):
            A[f"s_{name[-1]}_{i}"] = at(A[name], t)

if "--tests" in sys.argv:
    def raw(bones): return {"loop": "hold_on_last_frame", "animation_length": 1.0, "bones": bones}
    def v(x, y, z): return {"0.0": {"vector": [x, y, z]}}
    g = {"right_arm": {"rotation": v(-34, -43, 6)}, "left_arm": {"rotation": v(-40, -9, 0)}}
    for n, r in (("t_flip0", (0, 0, 0)), ("t_flipx", (180, 0, 0)), ("t_flipy", (0, 180, 0)), ("t_flipz", (0, 0, 180))):
        A[n] = raw({**g, "right_item": {"rotation": v(*r)}})
    A["t_bend_a"] = raw({"right_arm": {"rotation": v(-40, 0, 0), "bend": v(0, 45, 0)}, "left_arm": {"rotation": v(-40, 0, 0), "bend": v(0, -45, 0)},
                         "right_leg": {"bend": v(0, 45, 0)}, "left_leg": {"bend": v(0, -45, 0)}, "body": {"position": v(0, -3, 0)}, "torso": {"bend": v(0, 30, 0)}})
    A["t_bend_b"] = raw({"right_arm": {"rotation": v(-40, 0, 0), "bend": v(45, 0, 0)}, "left_arm": {"rotation": v(-40, 0, 0), "bend": v(-45, 0, 0)},
                         "right_leg": {"bend": v(45, 0, 0)}, "left_leg": {"bend": v(-45, 0, 0)}, "body": {"position": v(0, 3, 0)}, "torso": {"bend": v(30, 0, 0)}})

args = [a for a in sys.argv[1:] if not a.startswith("--")]
out = args[0] if args else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "maxi", "player_animations", "blood.json")
with open(out, "w", encoding="utf-8") as f:
    json.dump({"format_version": "1.8.0", "animations": A}, f, indent=1)
print(len(A), "vampire animations")
