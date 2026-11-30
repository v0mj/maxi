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
# The three scythe blows are not clips any more: client/anim/ScytheSwing computes them every frame.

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
