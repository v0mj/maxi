"""Paladin poses for PAL (Java ModelPart convention: arm x -1.57 = straight forward; right arm +z = outward).
One animation per skill id / combo step, normalised to 1 s (the client scales it to the server's pose ticks)."""
import json, sys
import os; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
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
# combo 1: two-handed overhead blow, stepping in
x = K(0, -0.5, 0.35, -2.9, 0.55, -0.9, 1, -0.8)
A["light_m1_0"] = fx(anim({
    "right_arm": (x, -0.1, 0.1), "left_arm": (x, 0.4, -0.1),
    "torso": (K(0, 0, 0.35, -0.15, 0.55, 0.35, 1, 0.3), None, None),
    "head": (K(0.35, -0.3, 0.55, 0.25), None, None),
    "right_leg": (K(0.35, 0, 0.55, -0.35), None, None), "left_leg": (K(0.55, 0.3), None, None)}),
    (0.55, "sparks", "right_arm"))
# combo 2: wide sweep right to left, body turning through it
A["light_m1_1"] = fx(anim({
    "right_arm": (-1.4, K(0, -1.3, 0.3, -1.45, 0.55, 1.0, 1, 0.9), 0.1),
    "left_arm": (K(0, -0.6, 0.55, 0.3), 0, K(0.55, -0.5)),
    "torso": (None, K(0, 0.55, 0.3, 0.65, 0.55, -0.6, 1, -0.5), None),
    "right_leg": (K(0.3, 0, 0.55, -0.4), None, None)}),
    (0.5, "sparks", "right_arm"))
# combo 3: leap-less ground slam, hammer from high overhead into the ground, knees bending
x = K(0, -0.4, 0.3, -3.05, 0.5, -0.6, 1, -0.55)
A["light_m1_2"] = fx(anim({
    "right_arm": (x, -0.15, 0.1), "left_arm": (x, 0.4, -0.1),
    "torso": (K(0, 0, 0.3, -0.25, 0.5, 0.55, 1, 0.45), None, None),
    "head": (K(0.3, -0.4, 0.5, 0.4), None, None),
    "right_leg": (K(0.5, -0.6), None, K(0.5, 0.12)), "left_leg": (K(0.5, 0.45), None, K(0.5, -0.12))}),
    (0.5, "flare", "right_arm"))
# hammer leap: crouch, then up with the hammer raised high behind the head
x = K(0, 0.5, 0.4, -3.0, 1, -3.05)
A["light_leap"] = fx(anim({
    "right_arm": (x, -0.1, 0.15), "left_arm": (x, 0.35, -0.15),
    "torso": (K(0, 0.25, 0.4, -0.3), None, None), "head": (K(0.4, -0.35), None, None),
    "right_leg": (K(0, 0.3, 0.4, -0.45), None, None), "left_leg": (K(0, -0.2, 0.4, 0.5), None, None)}),
    (0.4, "flare", "right_arm"))
# landing: the hammer comes down with the body, deep crouch
x = K(0, -3.0, 0.25, -0.5, 1, -0.5)
A["light_leap_land"] = fx(anim({
    "right_arm": (x, -0.15, 0.1), "left_arm": (x, 0.4, -0.1),
    "torso": (K(0, -0.2, 0.25, 0.6, 1, 0.45), None, None), "head": (K(0.25, 0.35), None, None),
    "right_leg": (K(0.25, -0.8), None, K(0.25, 0.15)), "left_leg": (K(0.25, 0.6), None, K(0.25, -0.15))}),
    (0.25, "flare", "hands"))
# consecrate: hammer raised, then driven into the ground while kneeling
x = K(0, -0.4, 0.35, -3.0, 0.55, -0.35, 1, -0.35)
A["light_consecrate"] = fx(anim({
    "right_arm": (x, -0.2, 0.05), "left_arm": (x, 0.45, -0.05),
    "torso": (K(0.35, -0.2, 0.55, 0.6, 1, 0.5), None, None), "head": (K(0.55, 0.5), None, None),
    "right_leg": (K(0.55, -1.2), None, None), "left_leg": (K(0.55, 0.9), None, None)}),
    (0.6, "motes", "hands"))
# throw: hammer drawn back over the shoulder, then hurled forward
A["light_throw"] = fx(anim({
    "right_arm": (K(0, -0.5, 0.35, -2.8, 0.55, -1.4, 1, -1.3), K(0.35, 0.4, 0.55, -0.2), 0.1),
    "left_arm": (K(0, 0, 0.35, -1.2, 0.55, 0.5), 0, -0.2),
    "torso": (None, K(0, 0, 0.35, 0.6, 0.55, -0.5, 1, -0.4), None),
    "right_leg": (K(0.55, -0.4), None, None)}),
    (0.55, "sparks", "right_arm"))
# judgement: the hand raised to heaven, then brought down to point at the condemned spot
A["light_judgement"] = fx(anim({
    "right_arm": (K(0, -0.3, 0.35, -3.0, 0.6, -3.0, 0.8, -1.2, 1, -1.1), 0, 0.1),
    "left_arm": (K(0, 0, 0.35, 0.3), 0, -0.25),
    "head": (K(0.35, -0.6, 0.8, 0.2), None, None)}),
    (0.35, "flare", "right_arm"), (0.8, "flare", "right_arm"))
# bastion: arms spread wide, palms out, feet planted
A["light_bastion"] = fx(anim({
    **pair(K(0, -0.3, 0.35, -1.6, 1, -1.5), 0, K(0, 0, 0.35, 0.8, 1, 0.75)),
    "torso": (K(0.35, -0.1), None, None),
    "right_leg": (None, None, 0.2), "left_leg": (None, None, -0.2)}),
    (0.35, "motes", "hands"))
# avatar: arms wide to the sky, head thrown back as the wings unfold
A["light_avatar"] = fx(anim({
    **pair(K(0, -0.2, 0.4, -2.6, 1, -2.5), 0, K(0, 0.1, 0.4, 0.7, 1, 0.65)),
    "head": (K(0.4, -0.7), None, None), "torso": (K(0.4, -0.2), None, None)}),
    (0.4, "flare", "hands"), (0.7, "motes", "hands"))

# angelfall: arms swept up and out as the wings lift you, legs together
A["light_angelfall"] = fx(anim({
    **pair(K(0, 0.3, 0.35, -2.9, 1, -2.8), 0, 0.35),
    "right_leg": (0.15, None, 0.03), "left_leg": (0.15, None, -0.03),
    "head": (K(0.35, -0.5), None, None)}),
    (0.35, "flare", "hands"))
# holy aegis: left arm braced forward behind the shield, hammer drawn back in the right
A["light_aegis"] = fx(anim({
    "left_arm": (K(0, -0.3, 0.3, -1.5), K(0.3, 0.5), 0),
    "right_arm": (K(0, -0.2, 0.3, 0.4), 0, 0.3),
    "torso": (None, K(0.3, -0.2), None),
    "right_leg": (K(0.3, 0.25), None, None), "left_leg": (K(0.3, -0.3), None, None)}),
    (0.3, "flare", "left_arm"))
out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "maxi", "player_animations", "light.json")
with open(out, "w", encoding="utf-8") as f:
    json.dump({"format_version": "1.8.0", "animations": A}, f, indent=1)
print(len(A), "paladin animations")


