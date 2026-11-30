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
# The scythe is held like a real one: both hands on the shaft, the blade reaching out low in front (the item model's
# hand transform tips it forward and down and turns the blade flat). A blow is a reap: the hips wind up, then turn
# through and carry both arms round, so the blade sweeps flat at knee-to-hip height through everything in front.
def reap(body_y, lead_leg, t_hit=0.38):
    """body_y: (windup, hit, follow, settle) yaw of the whole body. The hands keep one grip (arms in Minecraft hang
    straight down, so turning them would only roll the hands): the whole vampire turns, the blade sweeps flat round."""
    by = K(0, body_y[0], t_hit * 0.55, body_y[0] * 1.08, t_hit, body_y[1], 0.62, body_y[2], 1, body_y[3])
    lead, back = ("left_leg", "right_leg") if lead_leg == "left" else ("right_leg", "left_leg")
    return {
        "body": (None, by, None),
        "right_arm": (K(0, -0.55, t_hit, -0.65, 0.62, -0.6, 1, -0.6), -0.75, K(0, 0.12, t_hit, 0.08, 1, 0.1)),
        "left_arm": (K(0, -0.65, t_hit, -0.75, 0.62, -0.7, 1, -0.7), -0.15, K(0, 0.05, t_hit, 0, 1, 0)),
        "torso": (K(0, 0.08, t_hit, 0.25, 0.62, 0.18, 1, 0.1), None, None),
        "head": (K(0, 0, t_hit, -0.12, 1, -0.05), K(0, -body_y[0] * 0.45, t_hit, 0, 1, -body_y[3] * 0.35), None),
        lead: (K(0, 0, t_hit, -0.45, 1, -0.3), None, K(0, 0, t_hit, -0.08, 1, -0.05)),
        back: (K(0, 0, t_hit, 0.35, 1, 0.25), None, None)}


# blow 1: the reap from right to left
A["blood_m1_0"] = fx(anim(reap((1.45, -0.05, -1.35, -1.05), "left")), (0.36, "blood", "right_arm"))
# blow 2: the reap back, left to right
A["blood_m1_1"] = fx(anim(reap((-1.35, 0.05, 1.45, 1.1), "right")), (0.36, "blood", "right_arm"))
# blow 3: both hands lift the scythe high over the head, then it chops down in front and throws the wave
A["blood_m1_2"] = fx(anim({
    "right_arm": (K(0, -0.6, 0.32, -2.9, 0.5, -0.55, 0.7, -0.4, 1, -0.45), K(0, -0.1, 0.32, -0.15, 0.5, -0.3, 1, -0.25), K(0, 0.1, 0.5, 0.05)),
    "left_arm": (K(0, -0.7, 0.32, -2.85, 0.5, -0.65, 0.7, -0.5, 1, -0.55), K(0, 0.45, 0.32, 0.35, 0.5, 0.3, 1, 0.3), K(0, -0.1, 0.5, 0)),
    "torso": (K(0, 0, 0.32, -0.25, 0.5, 0.5, 1, 0.3), None, None),
    "head": (K(0, 0, 0.32, -0.35, 0.5, 0.2, 1, 0.1), None, None),
    "left_leg": (K(0, 0, 0.32, -0.15, 0.5, -0.6, 1, -0.45), None, None), "right_leg": (K(0, 0, 0.5, 0.45, 1, 0.3), None, None)}),
    (0.48, "blood", "right_arm"), (0.5, "drops", "right_arm"))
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
    from pal_pose_lib import keyval
    def still(bones, t):
        return anim({n: tuple(keyval(t, a) if isinstance(a, list) else a for a in axes) for n, axes in bones.items()})
    for name, bones in {"m1a": reap((1.45, -0.05, -1.35, -1.05), "left")}.items():
        for i, t in enumerate((0.0, 0.38, 0.62)):
            A[f"s_{name}_{i}"] = still(bones, t)

args = [a for a in sys.argv[1:] if not a.startswith("--")]
out = args[0] if args else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "maxi", "player_animations", "blood.json")
with open(out, "w", encoding="utf-8") as f:
    json.dump({"format_version": "1.8.0", "animations": A}, f, indent=1)
print(len(A), "vampire animations")
