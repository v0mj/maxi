"""Druid poses for PAL (Java ModelPart convention: arm x -1.57 = straight forward; right arm +z = outward).
One animation per skill id, normalised to 1 s (the client scales it to the server's pose ticks).
Writes src/main/resources/assets/maxi/player_animations/nature.json (overwrites it)."""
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
# staff shot: the staff thrust forward, the body turning behind it
A["nature_m1"] = fx(anim({
    "right_arm": (K(0, -0.6, 0.3, -1.75, 1, -1.6), K(0, 0.3, 0.3, -0.05), 0.05),
    "left_arm": (K(0, 0, 0.3, 0.35), 0, -0.15),
    "torso": (None, K(0, 0.2, 0.3, -0.25, 1, -0.2), None)}),
    (0.3, "leaves", "right_arm"))
# root grip: hands claw toward the ground, then rip upward
A["nature_root_grip"] = fx(anim({
    **pair(K(0, -0.3, 0.35, -1.2, 0.6, -1.9, 1, -1.8), 0, 0.3),
    "torso": (K(0.35, 0.25, 0.6, -0.05), None, None)}),
    (0.6, "growth", "hands"))
# tree of life: kneel with palms to the earth, then rise lifting both arms as the tree grows
A["nature_lifetree"] = fx(anim({
    **pair(K(0, -0.3, 0.3, -0.4, 0.5, -0.4, 0.9, -2.7), 0, K(0, 0, 0.9, 0.5)),
    "torso": (K(0, 0, 0.3, 0.5, 0.9, -0.1), None, None),
    "right_leg": (K(0, 0, 0.3, -1.1, 0.9, 0), None, None), "left_leg": (K(0, 0, 0.3, 0.8, 0.9, 0), None, None)}),
    (0.5, "growth", "hands"), (0.9, "bloom", "hands"))
# thorn wall: both arms swept out wide and low
A["nature_thornwall"] = fx(anim({
    **pair(K(0, -0.6, 0.4, -1.4), K(0, 0.6, 0.4, -0.3), K(0, 0, 0.4, 0.6)),
    "torso": (0.15, None, None)}),
    (0.4, "leaves", "hands"))
# blossom blessing: cradled to the chest, then opened to the sky
A["nature_blossom"] = fx(anim({
    **pair(K(0, -1.2, 0.35, -1.3, 0.7, -2.4), K(0, 0.6, 0.35, 0.7, 0.7, 0), K(0, 0, 0.7, 0.6)),
    "head": (K(0.7, -0.4), None, None)}),
    (0.7, "bloom", "hands"))
# earth giant: a fist raised high, then hammered down
A["nature_giant"] = fx(anim({
    "right_arm": (K(0, -0.3, 0.4, -2.9, 0.6, -0.6), 0, 0.1),
    "left_arm": (K(0, 0, 0.4, 0.4), 0, -0.2),
    "torso": (K(0.4, -0.2, 0.6, 0.45), None, None)}),
    (0.6, "leaves", "right_arm"))
# grove of the ancients: arms wide to the sky
A["nature_grove"] = fx(anim({
    **pair(K(0, -0.2, 0.4, -2.5), 0, K(0, 0, 0.4, 0.8)),
    "head": (K(0.4, -0.6), None, None)}),
    (0.4, "growth", "hands"), (0.8, "bloom", "hands"))
# grass hand (held): one hand clawed forward, steering the giant hand
A["nature_grasshand"] = fx(anim({
    "right_arm": (K(0, -0.8, 0.3, -1.7), 0, 0.05),
    "left_arm": (K(0, -0.3, 0.3, -0.9), K(0.3, 0.5), 0),
    "torso": (None, -0.2, None)}),
    (0.3, "leaves", "right_arm"))
# eternal spring: palms turned down in blessing, opening outward
A["nature_spring"] = fx(anim({
    **pair(K(0, -0.5, 0.4, -1.0, 1, -1.1), 0, K(0, 0, 0.4, 0.9)),
    "head": (K(0.4, 0.3), None, None)}),
    (0.4, "growth", "hands"))

out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "maxi", "player_animations", "nature.json")
with open(out, "w", encoding="utf-8") as f:
    json.dump({"format_version": "1.8.0", "animations": A}, f, indent=1)
print(len(A), "druid animations")
