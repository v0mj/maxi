"""Vampire (Blood path) models for GeckoLib: blood scythe + the NightEntity effects.
Shapes are built in Blockbench space (units = 1/16 block, y up, front = -Z, Euler applied X then Y then Z)
and written in Bedrock geo format exactly as Blockbench exports it (x mirrored). Open the files in Blockbench
to tweak them by hand afterwards.
Bone name prefixes pick the material pass: wood* = dark stone, leaf* = blood red, glow* = additive red glow + bloom.
Writes src/main/resources/assets/maxi/geo/<name>.geo.json and animations/<name>.animation.json."""
import json, math, os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "maxi")
FACE = {f: {"uv": [0, 0], "uv_size": [16, 16]} for f in ("north", "east", "south", "west")}
FACE.update({f: {"uv": [16, 16], "uv_size": [-16, -16]} for f in ("up", "down")})


def r3(v): return [round(x, 3) for x in v]


class Model:
    def __init__(self, name, bounds=(3, 3, 0)):
        self.name, self.bones, self.bounds = name, [], bounds

    def bone(self, name, parent=None, pivot=(0, 0, 0), rot=None):
        b = {"name": name, "pivot": r3([-pivot[0], pivot[1], pivot[2]]), "cubes": []}
        if parent: b["parent"] = parent
        if rot: b["rotation"] = r3([-rot[0], -rot[1], rot[2]])
        self.bones.append(b)
        return name

    def _b(self, name): return next(b for b in self.bones if b["name"] == name)

    def box(self, bone, frm, size, pivot=None, rot=None):
        """A cube from frm (min corner) with size, optionally rotated about pivot (Blockbench space)."""
        c = {"origin": r3([-(frm[0] + size[0]), frm[1], frm[2]]), "size": r3(size), "uv": FACE}
        if rot and any(abs(x) > 1e-4 for x in rot):
            p = pivot or [frm[i] + size[i] / 2 for i in range(3)]
            c["pivot"] = r3([-p[0], p[1], p[2]])
            c["rotation"] = r3([-rot[0], -rot[1], rot[2]])
        self._b(bone)["cubes"].append(c)

    def cen(self, bone, center, size, rot=None):
        self.box(bone, [center[i] - size[i] / 2 for i in range(3)], size, center, rot)

    def seg(self, bone, a, b, w, h, extend=0.0):
        """A beam from a to b: w across (local x), h deep (local z)."""
        d = [b[i] - a[i] for i in range(3)]
        L = math.sqrt(sum(x * x for x in d))
        if L < 1e-6: return
        n = [x / L for x in d]
        th = math.degrees(math.asin(max(-1, min(1, n[2]))))
        ph = math.degrees(math.atan2(-n[0], n[1]))
        frm = [a[0] - w / 2, a[1] - extend, a[2] - h / 2]
        self.box(bone, frm, [w, L + 2 * extend, h], a, [th, 0, ph])

    def write(self, anims):
        geo = {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": "geometry." + self.name, "texture_width": 16, "texture_height": 16,
                            "visible_bounds_width": self.bounds[0], "visible_bounds_height": self.bounds[1],
                            "visible_bounds_offset": [0, self.bounds[2], 0]},
            "bones": [{k: v for k, v in b.items() if k != "cubes" or v} for b in self.bones]}]}
        with open(os.path.join(ROOT, "geo", self.name + ".geo.json"), "w", encoding="utf-8") as f: json.dump(geo, f, indent=1)
        with open(os.path.join(ROOT, "animations", self.name + ".animation.json"), "w", encoding="utf-8") as f:
            json.dump({"format_version": "1.8.0", "animations": anims}, f, indent=1)


def loop(length, bones):
    return {"loop": True, "animation_length": length, "bones": bones}


def spin(axis, period, amount=360):
    v = [0, 0, 0]; v2 = [0, 0, 0]; v2["xyz".index(axis)] = amount
    return {"rotation": {"0.0": v, f"{period}": v2}}


def wave(expr_x="0", expr_y="0", expr_z="0"):
    return {"rotation": [expr_x, expr_y, expr_z]}


def S(freq_deg_per_s, amp, phase=0):  # molang sine in degrees
    return f"math.sin(q.anim_time*{freq_deg_per_s}+{phase})*{amp}"


def arc(m, bone, radius, a0, a1, n, breadth, thick, y=0.0, dz=0.0, taper=True, ends=0.35):
    """A horizontal crescent, convex toward the front (-Z): angles in degrees from straight ahead."""
    pts = []
    for i in range(n + 1):
        a = math.radians(a0 + (a1 - a0) * i / n)
        pts.append((radius * math.sin(a), y, -radius * math.cos(a) + dz))
    for i in range(n):
        k = (i + 0.5) / n
        bk = breadth * (ends + (1 - ends) * math.sin(math.pi * k)) if taper else breadth
        m.seg(bone, pts[i], pts[i + 1], thick, bk, extend=0.3)


# ---------------------------------------------------------------- blood scythe (item)
def scythe():
    m = Model("blood_scythe", (3, 4, 1))
    m.bone("scythe", pivot=(0, 0, 0))
    m.bone("wood_shaft", "scythe")
    m.seg("wood_shaft", (0, -6, 0), (0, 40, 0), 1.6, 1.6)
    m.cen("wood_shaft", (0, 40.5, 0), (3, 3, 3), (0, 45, 0))
    m.cen("wood_shaft", (0, -6.5, 0), (2.4, 2.4, 2.4), (45, 0, 45))
    m.bone("leaf_wraps", "scythe")
    for y in (6, 9, 12, 26):
        m.cen("leaf_wraps", (0, y, 0), (2.1, 1.2, 2.1))
    m.bone("glow_core", "scythe")
    m.cen("glow_core", (0, -6.5, 0), (1.4, 1.4, 1.4), (45, 0, 45))
    m.cen("glow_core", (0, 40.5, -1.6), (1, 1, 0.6))
    # the blade: a hook from the head curving forward and down; spine dark, blade red, cutting edge glowing
    c, R = (0, 27, 0), 14.0
    def P(rad, deg): a = math.radians(deg); return (0, c[1] + rad * math.sin(a), c[2] - rad * math.cos(a))
    angs = [90 - i * 13 for i in range(10)]  # 90 .. -27
    m.bone("wood_spine", "scythe")
    m.bone("leaf_blade", "scythe")
    m.bone("glow_edge", "scythe")
    for i in range(len(angs) - 1):
        k = i / (len(angs) - 2)
        m.seg("wood_spine", P(R, angs[i]), P(R, angs[i + 1]), 1.0, 1.6 * (1 - 0.5 * k), extend=0.3)
        br = 4.2 * (1 - 0.75 * k)
        m.seg("leaf_blade", P(R - 0.8 - br / 2, angs[i]), P(R - 0.8 - br / 2 * 0.9, angs[i + 1]), 0.6, br, extend=0.3)
        m.seg("glow_edge", P(R - 0.9 - br, angs[i]), P(R - 0.9 - br * 0.85, angs[i + 1]), 0.4, 0.7, extend=0.3)
    m.write({"loop": loop(2, {"glow_core": {"scale": {"0.0": [1, 1, 1], "1.0": [1.25, 1.25, 1.25], "2.0": [1, 1, 1]}}})})


# ---------------------------------------------------------------- slash arc (combo blows 1 and 2)
def slash():
    m = Model("night_slash", (6, 2, 0))
    m.bone("arc")
    m.bone("glow_arc", "arc")
    m.bone("leaf_arc", "arc")
    arc(m, "glow_arc", 28, -80, 80, 14, 4.5, 1.0)
    arc(m, "leaf_arc", 26, -60, 60, 10, 1.6, 0.6)
    m.write({"loop": loop(1, {})})


# ---------------------------------------------------------------- thrown blood wave (combo blow 3)
def wave_model():
    m = Model("night_wave", (5, 2, 0))
    m.bone("wave")
    m.bone("glow_wave", "wave")
    m.bone("leaf_wave", "wave")
    arc(m, "glow_wave", 20, -75, 75, 12, 6, 2.2)
    arc(m, "glow_wave", 16, -55, 55, 8, 2.5, 1.2, dz=5)
    arc(m, "leaf_wave", 19, -60, 60, 10, 2.2, 1.0)
    m.write({"loop": loop(0.5, {"glow_wave": {"scale": {"0.0": [1, 1, 1], "0.25": [1.06, 1.25, 1.06], "0.5": [1, 1, 1]}}})})


# ---------------------------------------------------------------- bat swarm (dash)
def bat(m, parent, i, at, scale=1.0):
    b = m.bone(f"bat{i}", parent, at)
    m.bone(f"wood_bat{i}", b, at)
    x, y, z = at
    s = scale
    m.cen(f"wood_bat{i}", (x, y, z), (2 * s, 1.8 * s, 3 * s))
    m.cen(f"wood_bat{i}", (x, y + 0.4 * s, z - 2 * s), (1.6 * s, 1.6 * s, 1.4 * s))
    m.bone(f"glow_bateyes{i}", b, at)
    m.cen(f"glow_bateyes{i}", (x, y + 0.6 * s, z - 2.75 * s), (1.3 * s, 0.4 * s, 0.2 * s))
    for side in (-1, 1):
        w = m.bone(f"wood_batwing{i}{'lr'[side > 0]}", b, (x + side * s, y + 0.5 * s, z))
        m.box(w, [x + (s if side > 0 else -6 * s), y + 0.4 * s, z - 1.5 * s], [5 * s, 0.3 * s, 3 * s])
        m.box(w, [x + (6 * s if side > 0 else -8 * s), y + 0.4 * s, z - 0.5 * s], [2 * s, 0.3 * s, 2 * s])
    return b


def bats():
    m = Model("night_bats", (4, 4, 1))
    m.bone("swarm", pivot=(0, 0, 0))
    spots = [(9, 6, 0), (-8, 10, 3), (4, 16, -9), (-5, 22, -5), (11, 24, 4), (-11, 17, -2), (2, 28, 7), (-3, 4, 9), (7, 12, 10)]
    anims = {"swarm": spin("y", 0.8, -360)}
    for i, p in enumerate(spots):
        bat(m, "swarm", i, p, 1.0 + (i % 3) * 0.15)
        for side, sgn in (("l", 1), ("r", -1)):
            anims[f"wood_batwing{i}{side}"] = wave(expr_z=f"{sgn}*{S(1800, 55, i * 40)}")
        anims[f"bat{i}"] = {"position": ["0", S(700, 1.5, i * 70), "0"]}
    m.write({"loop": loop(2, anims)})


# ---------------------------------------------------------------- blood moon
def moon():
    m = Model("night_moon", (5, 5, 0))
    m.bone("moon", pivot=(0, 0, 0))
    m.bone("leaf_moon", "moon")
    m.bone("glow_moon", "moon")
    for rot in ((0, 0, 0), (45, 45, 0), (0, 45, 45), (45, 0, 45)):
        m.cen("leaf_moon", (0, 0, 0), (15, 15, 15), rot)
        m.cen("glow_moon", (0, 0, 0), (18.5, 18.5, 18.5), rot)
    m.bone("glow_ring", "moon")
    n = 24
    for i in range(n):
        a0, a1 = 2 * math.pi * i / n, 2 * math.pi * (i + 1) / n
        m.seg("glow_ring", (24 * math.cos(a0), 0, 24 * math.sin(a0)), (24 * math.cos(a1), 0, 24 * math.sin(a1)), 0.6, 1.2, extend=0.4)
    m.write({"loop": loop(8, {"moon": spin("y", 8), "glow_ring": {"rotation": {"0.0": [12, 0, 6], "4.0": [-12, 0, -6], "8.0": [12, 0, 6]}}})})


# ---------------------------------------------------------------- blood chains (burst from the ground)
def chains():
    m = Model("night_chains", (4, 4, 1))
    m.bone("chains", pivot=(0, 0, 0))
    m.bone("leaf_links", "chains")
    m.bone("glow_links", "chains")
    for c in range(3):
        start = c * 120
        pts = []
        for i in range(13):
            k = i / 12
            a = math.radians(start + k * 210)
            r = 10 - 6.5 * k
            pts.append((r * math.cos(a), k * 34, r * math.sin(a)))
        for i in range(12):
            if i % 2 == 0: m.seg("leaf_links", pts[i], pts[i + 1], 0.9, 2.2, extend=0.4)
            else: m.seg("leaf_links", pts[i], pts[i + 1], 2.2, 0.9, extend=0.4)
            if i % 3 == 1: m.seg("glow_links", pts[i], pts[i + 1], 0.5, 0.5)
    m.bone("glow_pool", "chains")
    m.cen("glow_pool", (0, 0.1, 0), (22, 0.2, 22), (0, 45, 0))
    m.cen("glow_pool", (0, 0.1, 0), (22, 0.2, 22))
    m.write({"loop": loop(2, {"chains": {"rotation": {"0.0": [0, 0, 0], "1.0": [0, -18, 0], "2.0": [0, 0, 0]}}})})


# ---------------------------------------------------------------- night cloak (bat wings folded round you)
def cloak():
    m = Model("night_cloak", (3, 3, 1))
    m.bone("cloak", pivot=(0, 0, 0))
    for side in (-1, 1):
        name = "l" if side > 0 else "r"
        wing = m.bone(f"wing_{name}", "cloak", (side * 3, 26, 3))
        m.bone(f"wood_panel_{name}", wing, (side * 3, 26, 3))
        m.bone(f"leaf_rib_{name}", wing, (side * 3, 26, 3))
        m.bone(f"glow_rib_{name}", wing, (side * 3, 26, 3))
        n = 6
        for i in range(n):
            a0 = math.radians(20 + 160 * i / n)
            a1 = math.radians(20 + 160 * (i + 1) / n)
            # around the body from the back (z+) to the front (z-), on this side
            def at(a, y, r): return (side * r * math.sin(a), y, r * math.cos(a))
            mid = (a0 + a1) / 2
            top, bot = at(mid, 27, 4.5), at(mid, 1, 8.5)
            width = 2 * 7.5 * math.sin((a1 - a0) / 2) + 0.6
            # a panel from the shoulder flaring out to the hem: seg with breadth along the circle
            m.seg(f"wood_panel_{name}", bot, top, width, 0.5)
            rib_bot, rib_top = at(a1, 0, 9.2), at(a1, 28, 4.6)
            m.seg(f"leaf_rib_{name}", rib_bot, rib_top, 0.8, 0.8)
            m.seg(f"glow_rib_{name}", at(a1, 0, 9.6), at(a1, 2.5, 9.0), 0.6, 0.6)
        m.seg(f"leaf_rib_{name}", (side * 3, 26, 3), (side * 7, 33, 4), 1.2, 1.2)
        m.cen(f"glow_rib_{name}", (side * 7, 33.5, 4), (1, 1, 1), (45, 0, 45))
    m.write({"loop": loop(2, {"wing_l": {"rotation": {"0.0": [0, 0, 0], "1.0": [0, 6, 2], "2.0": [0, 0, 0]}},
                                "wing_r": {"rotation": {"0.0": [0, 0, 0], "1.0": [0, -6, -2], "2.0": [0, 0, 0]}}})})


# ---------------------------------------------------------------- vampire lord's wings
def wings():
    m = Model("night_wings", (6, 4, 1))
    m.bone("wings", pivot=(0, 0, 0))
    S_, E, W = (0, 0, 0), (10, 8, 2), (22, 11, 3)
    tips = [(38, 6, 5), (34, -8, 5), (24, -16, 4), (8, -13, 1)]
    anims = {}
    for side in (-1, 1):
        name = "l" if side > 0 else "r"
        def P(v): return (side * (v[0] + 3), v[1] + 22, v[2] + 3)
        wing = m.bone(f"wing_{name}", "wings", P(S_))
        bones, panel, glow = f"leaf_wbone_{name}", f"wood_membrane_{name}", f"glow_wtip_{name}"
        m.bone(bones, wing, P(S_)); m.bone(panel, wing, P(S_)); m.bone(glow, wing, P(S_))
        m.seg(bones, P(S_), P(E), 1.6, 1.6, 0.4)
        m.seg(bones, P(E), P(W), 1.3, 1.3, 0.4)
        for t in tips[:3]: m.seg(bones, P(W), P(t), 0.8, 0.8, 0.3)
        m.seg(bones, P(E), P(tips[3]), 0.8, 0.8, 0.3)
        for t in tips[:3]: m.cen(glow, P(t), (1.1, 1.1, 1.1), (45, 0, 45))
        m.cen(glow, P(W), (1.4, 1.4, 1.4), (45, 0, 45))
        # membrane: flat panels filling the triangles between the bones
        tris = [(W, tips[0], tips[1]), (W, tips[1], tips[2]), (W, tips[2], E), (E, tips[2], tips[3]), (S_, E, tips[3])]
        for a, b, c in tris:
            A, B, C = P(a), P(b), P(c)
            mid_bc = tuple((B[i] + C[i]) / 2 for i in range(3))
            base = math.dist(B, C)
            for f, wk in ((0.0, 0.62), (0.45, 0.42)):  # two slabs: wide near the far edge, narrow toward the apex
                start = tuple(A[i] + (mid_bc[i] - A[i]) * f for i in range(3))
                m.seg(panel, start, mid_bc, base * wk, 0.35)
        anims[f"wing_{name}"] = {"rotation": [f"{side}*({S(360, 22)} - 18)", f"{-side}*({S(360, 14, 60)} + 10)", f"{side}*{S(360, 12, 30)}"]}
    m.write({"loop": loop(1, anims)})


# ---------------------------------------------------------------- shadow servant
def servant():
    m = Model("night_servant", (2, 3, 1))
    m.bone("body", pivot=(0, 0, 0))
    m.bone("wood_body", "body")
    m.box("wood_body", [-3, 2, -2], [6, 10, 4.5])
    m.box("wood_body", [-4, 0, -2.5], [8, 5, 5.5], (0, 2.5, 0), (8, 0, 0))
    m.box("wood_body", [-3.5, 12, -2], [7, 8, 4])
    head = m.bone("head", "body", (0, 20, 0))
    m.bone("wood_head", head, (0, 20, 0))
    m.box("wood_head", [-3, 20, -3], [6, 6, 6])
    m.box("wood_head", [-2.5, 26, -2.5], [1.2, 1.6, 1.2], (-2, 26, -2), (0, 0, 20))
    m.box("wood_head", [1.3, 26, -2.5], [1.2, 1.6, 1.2], (2, 26, -2), (0, 0, -20))
    m.bone("glow_eyes", head, (0, 20, 0))
    m.box("glow_eyes", [-2.2, 23, -3.2], [1.4, 0.7, 0.3])
    m.box("glow_eyes", [0.8, 23, -3.2], [1.4, 0.7, 0.3])
    m.bone("leaf_collar", "body", (0, 19, 0))
    m.box("leaf_collar", [-4.5, 18, -1], [9, 4, 3.5], (0, 18, 1), (-15, 0, 0))
    anims = {"head": {"rotation": ["0", S(200, 8), "0"]}}
    for side in (-1, 1):
        name = "l" if side > 0 else "r"
        arm = m.bone(f"arm_{name}", "body", (side * 4.5, 19, 0))
        m.bone(f"wood_arm_{name}", arm, (side * 4.5, 19, 0))
        m.box(f"wood_arm_{name}", [side * 4.5 - 1.25, 10, -1.25], [2.5, 9.5, 2.5])
        m.bone(f"leaf_claw_{name}", arm, (side * 4.5, 19, 0))
        for k in (-0.8, 0, 0.8):
            m.seg(f"leaf_claw_{name}", (side * 4.5 + k, 10.2, -0.8), (side * 4.5 + k * 1.3, 7.2, -2.0), 0.4, 0.4)
        wing = m.bone(f"swing_{name}", "body", (side * 2, 18, 2))
        m.bone(f"wood_swing_{name}", wing, (side * 2, 18, 2))
        m.bone(f"leaf_swingbone_{name}", wing, (side * 2, 18, 2))
        root, el, t1, t2, t3 = (side * 2, 18, 2), (side * 9, 24, 4), (side * 17, 22, 5), (side * 15, 13, 5), (side * 8, 10, 3)
        m.seg(f"leaf_swingbone_{name}", root, el, 0.9, 0.9, 0.3)
        for t in (t1, t2, t3): m.seg(f"leaf_swingbone_{name}", el, t, 0.5, 0.5, 0.2)
        for a, b in ((t1, t2), (t2, t3), (t3, root)):
            mid = tuple((a[i] + b[i]) / 2 for i in range(3))
            m.seg(f"wood_swing_{name}", el, mid, math.dist(a, b) * 0.75, 0.3)
        anims[f"swing_{name}"] = {"rotation": [f"{S(540, 10)}", f"{-side}*({S(540, 30)} + 20)", "0"]}
        anims[f"arm_{name}"] = {"rotation": [f"-20 + {S(220, 10, side * 90)}", "0", f"{-side * 8}"]}
    m.write({
        "loop": loop(2, anims),
        "strike": {"loop": False, "animation_length": 0.45, "bones": {
            "arm_l": {"rotation": {"0.0": [-20, 0, -8], "0.15": [-150, 10, -15], "0.3": [-30, -20, -5], "0.45": [-20, 0, -8]}},
            "arm_r": {"rotation": {"0.0": [-20, 0, 8], "0.2": [-140, -10, 15], "0.35": [-25, 20, 5], "0.45": [-20, 0, 8]}},
            "body": {"rotation": {"0.0": [0, 0, 0], "0.2": [25, 0, 0], "0.45": [0, 0, 0]}}}}})


# ---------------------------------------------------------------- blood rain cloud
def cloud():
    m = Model("night_cloud", (14, 4, 0))
    m.bone("cloud", pivot=(0, 0, 0))
    m.bone("leaf_cloud", "cloud")
    m.bone("wood_cloud", "cloud")
    m.bone("glow_drips", "cloud")
    puffs = [(0, 0, 0, 14, 7), (9, -1, 4, 10, 6), (-8, 1, 5, 11, 6), (5, 1, -9, 10, 6), (-6, -1, -8, 11, 5), (12, 0, -4, 7, 5), (-12, 0, -2, 8, 5), (2, 2, 11, 8, 5), (0, 3, 0, 9, 5)]
    for x, y, z, s, h in puffs:
        m.cen("leaf_cloud", (x, y, z), (s, h, s), (0, (x * 7) % 45, 0))
        m.cen("wood_cloud", (x, y - h / 2 + 0.6, z), (s * 1.08, 1.2, s * 1.08), (0, (x * 7) % 45, 0))
    for i in range(14):
        a, r = i * 2.4, 3 + (i * 37 % 10)
        x, z = r * math.cos(a), r * math.sin(a)
        m.cen("glow_drips", (x, -4 - (i % 3), z), (0.5, 2.5 + (i % 3), 0.5))
    m.write({"loop": loop(10, {"cloud": spin("y", 10), "glow_drips": {"position": {"0.0": [0, 0, 0], "5.0": [0, -0.8, 0], "10.0": [0, 0, 0]}}})})


if __name__ == "__main__":
    for f in (scythe, slash, wave_model, bats, moon, chains, cloak, wings, servant, cloud): f()
    print("blood models written")
