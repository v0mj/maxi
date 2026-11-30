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
    """The blade's path: segments light up one after another round the arc and fade behind it (a swept trail)."""
    m = Model("night_slash", (7, 2, 0))
    m.bone("arc")
    n, R, a0, a1 = 18, 30, 80, -80
    anims = {}
    for i in range(n):
        A0, A1 = math.radians(a0 + (a1 - a0) * i / n), math.radians(a0 + (a1 - a0) * (i + 1) / n)
        p0 = (R * math.sin(A0), 0, -R * math.cos(A0)); p1 = (R * math.sin(A1), 0, -R * math.cos(A1))
        mid = tuple((p0[k] + p1[k]) / 2 for k in range(3))
        k = (i + 0.5) / n
        br = 7.5 * (0.25 + 0.75 * math.sin(math.pi * min(1, k * 1.15)))
        for mat, w, b in (("glow", 1.6, br), ("leaf", 0.8, br * 0.35)):
            name = f"{mat}_s{i}"
            m.bone(name, "arc", mid)
            m.seg(name, p0, p1, w, b, extend=0.35)
            t = 0.01 + i * 0.011
            anims[name] = {"scale": {"0.0": [0.01, 0.01, 0.01], f"{t:.3f}": [0.01, 0.01, 0.01], f"{t + 0.03:.3f}": [1.15, 1.3, 1.15],
                                     f"{t + 0.09:.3f}": [1, 1, 1], f"{t + 0.2:.3f}": [0.6, 0.2, 0.6], f"{t + 0.26:.3f}": [0.01, 0.01, 0.01]}}
    m.write({"loop": {"loop": "hold_on_last_frame", "animation_length": 0.5, "bones": anims}})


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
def bat(m, parent, i, at, s=1.0):
    """One bat: dark body and ears, red-glowing eyes, wide red membrane wings (each wing a bone)."""
    b = m.bone(f"bat{i}", parent, at)
    x, y, z = at
    m.bone(f"wood_bat{i}", b, at)
    m.cen(f"wood_bat{i}", (x, y, z + 0.3 * s), (2.2 * s, 2 * s, 3.4 * s))
    m.cen(f"wood_bat{i}", (x, y + 0.5 * s, z - 2 * s), (2 * s, 1.8 * s, 1.6 * s))
    m.cen(f"wood_bat{i}", (x - 0.7 * s, y + 1.7 * s, z - 2 * s), (0.5 * s, 1 * s, 0.4 * s))
    m.cen(f"wood_bat{i}", (x + 0.7 * s, y + 1.7 * s, z - 2 * s), (0.5 * s, 1 * s, 0.4 * s))
    m.bone(f"glow_bateyes{i}", b, at)
    m.cen(f"glow_bateyes{i}", (x - 0.5 * s, y + 0.7 * s, z - 2.85 * s), (0.5 * s, 0.4 * s, 0.2 * s))
    m.cen(f"glow_bateyes{i}", (x + 0.5 * s, y + 0.7 * s, z - 2.85 * s), (0.5 * s, 0.4 * s, 0.2 * s))
    for side in (-1, 1):
        n = "lr"[side > 0]
        piv = (x + side * 1.1 * s, y + 0.6 * s, z)
        w = m.bone(f"batwing{i}{n}", b, piv)
        m.bone(f"leaf_batmem{i}{n}", w, piv)
        m.bone(f"wood_batbone{i}{n}", w, piv)
        tip = (x + side * 8 * s, y + 1.5 * s, z + 0.5 * s)
        m.seg(f"wood_batbone{i}{n}", piv, tip, 0.5 * s, 0.5 * s)
        for k, (dx, dz) in enumerate(((7, 2.5), (5, 3.2), (2.5, 3))):
            m.seg(f"leaf_batmem{i}{n}", (x + side * 1.2 * s, y + 0.6 * s, z + (k - 1) * 0.6 * s), (x + side * dx * s, y + 1.1 * s, z + dz * s), 2.2 * s, 0.25 * s)
    return b


def bats():
    m = Model("night_bats", (5, 4, 1))
    m.bone("swarm", pivot=(0, 0, 0))
    spots = [(10, 6, 2), (-9, 11, 4), (5, 18, -8), (-6, 24, -4), (12, 25, 6), (-12, 18, -1), (2, 30, 8), (-4, 5, 10), (8, 13, 12), (-2, 15, -12), (14, 10, -6)]
    anims = {"swarm": spin("y", 1.2, -360)}
    for i, p in enumerate(spots):
        bat(m, "swarm", i, p, 1.5 + (i % 3) * 0.25)
        for n, sg in (("l", 1), ("r", -1)):
            anims[f"batwing{i}{n}"] = {"rotation": ["0", "0", f"{sg}*({S(2000 + i * 90, 60, i * 47)})"]}
        anims[f"bat{i}"] = {"position": [S(500, 2.5, i * 50), S(800, 2.5, i * 70), S(650, 2, i * 30)],
                            "rotation": [S(900, 10, i * 20), "0", S(700, 15, i * 33)]}
    m.write({"loop": loop(4, anims)})


# ---------------------------------------------------------------- blood moon
def ball(m, bone, r, step=2.0, crater=None):
    """A round voxel ball: stacked octagonal slices."""
    y = -r + step / 2
    while y < r:
        w = 2 * math.sqrt(max(0.0, r * r - y * y))
        if w > 0.5:
            m.cen(bone, (0, y, 0), (w * 0.92, step + 0.05, w * 0.92))
            m.cen(bone, (0, y, 0), (w * 0.92, step + 0.05, w * 0.92), (0, 45, 0))
        y += step


def moon():
    m = Model("night_moon", (5, 5, 0))
    m.bone("moon", pivot=(0, 0, 0))
    m.bone("leaf_moon", "moon")
    ball(m, "leaf_moon", 12, 1.5)
    m.bone("wood_craters", "moon")
    for (a, e, s_) in ((20, 25, 4), (-40, -10, 3), (70, 40, 2.5), (-10, -45, 3.5), (150, 10, 4), (-120, 30, 3)):
        A, E = math.radians(a), math.radians(e)
        d = (math.sin(A) * math.cos(E), math.sin(E), -math.cos(A) * math.cos(E))
        c = tuple(d[k] * 11.6 for k in range(3))
        th = math.degrees(math.asin(d[2])); ph = math.degrees(math.atan2(-d[0], d[1]))
        m.box("wood_craters", [c[0] - s_ / 2, c[1] - 0.4, c[2] - s_ / 2], [s_, 0.8, s_], c, [th - 90 if False else th, 0, ph])
    m.write({"loop": loop(12, {"leaf_moon": spin("z", 24), "wood_craters": spin("z", 24)})})


# ---------------------------------------------------------------- blood chains: the burst round the foe's feet
def chains():
    m = Model("night_chains", (4, 4, 1))
    m.bone("chains", pivot=(0, 0, 0))
    m.bone("leaf_links", "chains")
    m.bone("glow_links", "chains")
    for c in range(4):
        start = c * 90
        pts = []
        for i in range(11):
            k = i / 10
            a = math.radians(start + k * 160)
            r = 11 - 6 * k
            pts.append((r * math.cos(a), k * 22, r * math.sin(a)))
        for i in range(10):
            if i % 2 == 0: m.seg("leaf_links", pts[i], pts[i + 1], 0.7, 2.4, extend=0.3)
            else: m.seg("leaf_links", pts[i], pts[i + 1], 2.4, 0.7, extend=0.3)
            if i % 2 == 1: m.seg("glow_links", pts[i], pts[i + 1], 0.35, 0.35)
    m.bone("glow_pool", "chains")
    for x, z, w in ((0, 0, 20), (6, 3, 9), (-5, -6, 8), (-6, 5, 7)):
        m.cen("glow_pool", (x, 0.08, z), (w, 0.15, w), (0, 45, 0))
        m.cen("glow_pool", (x, 0.08, z), (w * 0.9, 0.15, w * 0.9))
    m.write({"loop": loop(2, {"chains": {"rotation": {"0.0": [0, 0, 0], "1.0": [0, -12, 0], "2.0": [0, 0, 0]}}})})


def chainlink():
    """One tile of chain, 8 units (half a block) along -Z: a flat link and a standing link."""
    m = Model("night_chainlink", (2, 2, 0))
    m.bone("link")
    m.bone("leaf_link", "link")
    m.bone("glow_link", "link")

    def ring(z0, flat):
        L, W, t = 5.4, 3.2, 0.9
        if flat:
            m.box("leaf_link", [-W / 2, -t / 2, z0 - L], [t, t, L]); m.box("leaf_link", [W / 2 - t, -t / 2, z0 - L], [t, t, L])
            m.box("leaf_link", [-W / 2, -t / 2, z0 - L], [W, t, t]); m.box("leaf_link", [-W / 2, -t / 2, z0 - t], [W, t, t])
        else:
            m.box("leaf_link", [-t / 2, -W / 2, z0 - L], [t, t, L]); m.box("leaf_link", [-t / 2, W / 2 - t, z0 - L], [t, t, L])
            m.box("leaf_link", [-t / 2, -W / 2, z0 - L], [t, W, t]); m.box("leaf_link", [-t / 2, -W / 2, z0 - t], [t, W, t])
        m.cen("glow_link", (0, 0, z0 - L / 2), (0.3, 0.3, L * 0.7))
    ring(1.0, True)
    ring(-3.0, False)
    m.write({"loop": loop(1, {})})


# ---------------------------------------------------------------- blood drain stream
def stream():
    """One tile of the blood stream, 16 units (a block) along -Z; drops ride along it toward the hand (+Z)."""
    m = Model("night_stream", (2, 2, 0))
    m.bone("stream")
    m.bone("glow_core", "stream")
    m.seg("glow_core", (0, 0, 0.2), (0, 0, -16.2), 1.0, 1.0)
    m.bone("leaf_tube", "stream")
    for k in range(4):
        z0 = -k * 4
        m.seg("leaf_tube", (0.25 * math.sin(k), 0.25 * math.cos(k * 1.3), z0 + 0.3), (0.25 * math.sin(k + 1), 0.25 * math.cos(k * 1.3 + 1.3), z0 - 4.3), 2.1, 2.1)
    anims = {"glow_core": {"scale": {"0.0": [1, 1, 1], "0.25": [1.5, 1.5, 1], "0.5": [1, 1, 1]}}}
    for j in range(3):
        b = f"drop{j}"
        m.bone(b, "stream", (0, 0, -16))
        m.bone(f"leaf_drop{j}", b, (0, 0, -16))
        m.bone(f"glow_drop{j}", b, (0, 0, -16))
        m.cen(f"leaf_drop{j}", (0, 0, -16), (2.4, 2.4, 3.2), (0, 0, 45))
        m.cen(f"glow_drop{j}", (0, 0, -16), (1.4, 1.4, 4.0), (0, 0, 45))
        off = j / 3
        if j == 0:
            frames = {"0.0": [0, 0, 0], "0.5": [0, 0, 16]}
        else:
            t = round((1 - off) * 0.5, 3)
            frames = {"0.0": [0, 0, off * 16], f"{t}": [0, 0, 15.99], f"{t + 0.001:.3f}": [0, 0, 0], "0.5": [0, 0, off * 16]}
        anims[b] = {"position": frames}
    m.write({"loop": loop(0.5, anims)})


# ---------------------------------------------------------------- bat wings: the vampire lord's (flapping) and the night cloak (wrapping round you)
def wings():
    m = Model("night_wings", (7, 5, 1))
    m.bone("wings", pivot=(0, 0, 0))
    S_ = (0, 0, 0)
    E, W = (7, 7, 2), (15, 13, 3)
    tips = [(31, 16, 6), (36, 4, 7), (31, -6, 6), (21, -10, 4), (9, -9, 2)]
    loop_a, wrap_a = {}, {}
    for side in (-1, 1):
        name = "l" if side > 0 else "r"

        def P(v): return (side * (v[0] + 2.5), v[1] + 21, v[2] + 2.5)
        wing = m.bone(f"wing_{name}", "wings", P(S_))
        bones, panel, glow = f"wood_wbone_{name}", f"leaf_membrane_{name}", f"glow_wtip_{name}"
        m.bone(bones, wing, P(S_))
        m.bone(panel, wing, P(S_))
        m.bone(glow, wing, P(S_))
        m.seg(bones, P(S_), P(E), 1.8, 1.8, 0.4)
        m.seg(bones, P(E), P(W), 1.4, 1.4, 0.4)
        for t in tips[:4]: m.seg(bones, P(W), P(t), 0.7, 0.7, 0.3)
        m.seg(bones, P(E), P(tips[4]), 0.7, 0.7, 0.3)
        m.cen(glow, P(W), (1.2, 1.2, 1.2), (45, 0, 45))
        m.seg(glow, P(W), P((W[0] - 1.5, W[1] + 3.5, W[2])), 0.5, 0.5)  # the thumb claw
        for t in tips[:4]: m.cen(glow, P(t), (0.9, 0.9, 0.9), (45, 0, 45))
        # membrane: flat slabs filling the triangles between the finger bones
        tris = [(W, tips[0], tips[1]), (W, tips[1], tips[2]), (W, tips[2], tips[3]), (W, tips[3], E), (E, tips[3], tips[4]), (S_, E, tips[4])]
        for a, b, c in tris:
            A, B, C = P(a), P(b), P(c)
            mid_bc = tuple((B[i] + C[i]) / 2 for i in range(3))
            base = math.dist(B, C)
            for f, wk in ((0.0, 0.35), (0.3, 0.55), (0.6, 0.75)):
                st = tuple(A[i] + (mid_bc[i] - A[i]) * f for i in range(3))
                en = tuple(A[i] + (mid_bc[i] - A[i]) * min(1, f + 0.45) for i in range(3))
                m.seg(panel, st, en, base * wk, 0.3)
        loop_a[f"wing_{name}"] = {"rotation": [f"{S(360, 4, 90)}", f"{side}*({S(360, 9, 60)} + 26)", f"{side}*({S(360, 15)} + 6)"]}
        wrap_a[f"wing_{name}"] = {"rotation": {"0.0": [0, side * 20, side * 10], "0.15": [0, -side * 30, side * 25],
                                               "0.4": [10, -side * 115, -side * 5], "0.9": [8, -side * 122, -side * 8], "1.1": [0, -side * 105, -side * 15]}}
    m.write({"loop": loop(2, loop_a), "wrap": {"loop": "hold_on_last_frame", "animation_length": 1.1, "bones": wrap_a}})


# ---------------------------------------------------------------- shadow servant
def servant():
    m = Model("night_servant", (2, 3, 1))
    m.bone("body", pivot=(0, 0, 0))
    m.bone("wood_body", "body")
    m.box("wood_body", [-3, 3, -2], [6, 9, 4.5])
    m.box("wood_body", [-3.5, 12, -2], [7, 8, 4])
    m.bone("leaf_robe", "body", (0, 12, 0))
    for k, (w, d, y0, h) in enumerate(((7, 5, 6, 6), (8, 5.6, 2, 5), (8.6, 6, -1, 4))):
        m.box("leaf_robe", [-w / 2, y0, -d / 2], [w, h, d], (0, y0 + h, 0), (6 + k * 3, 0, 0))
    for j in range(5):
        x = -3.6 + j * 1.8
        m.box("leaf_robe", [x - 0.6, -3 - (j % 2) * 1.5, -1], [1.2, 2.5 + (j % 2) * 1.5, 3])
    head = m.bone("head", "body", (0, 20, 0))
    m.bone("wood_head", head, (0, 20, 0))
    m.box("wood_head", [-3, 20, -3], [6, 6, 6])
    m.box("wood_head", [-2.8, 26, -2.5], [1.2, 2.2, 1.2], (-2, 26, -2), (0, 0, 22))
    m.box("wood_head", [1.6, 26, -2.5], [1.2, 2.2, 1.2], (2, 26, -2), (0, 0, -22))
    m.bone("glow_eyes", head, (0, 20, 0))
    m.box("glow_eyes", [-2.3, 23, -3.25], [1.5, 0.8, 0.3])
    m.box("glow_eyes", [0.8, 23, -3.25], [1.5, 0.8, 0.3])
    m.box("glow_eyes", [-0.9, 20.6, -3.25], [0.4, 0.9, 0.3])
    m.box("glow_eyes", [0.5, 20.6, -3.25], [0.4, 0.9, 0.3])
    m.bone("leaf_collar", "body", (0, 19, 0))
    m.box("leaf_collar", [-5, 18, -0.5], [10, 6, 3.5], (0, 18, 1), (-18, 0, 0))
    anims = {"head": {"rotation": [S(150, 5), S(200, 10), "0"]}, "leaf_robe": {"rotation": [S(300, 6), "0", S(240, 4)]}}
    for side in (-1, 1):
        name = "l" if side > 0 else "r"
        arm = m.bone(f"arm_{name}", "body", (side * 4.5, 19, 0))
        m.bone(f"wood_arm_{name}", arm, (side * 4.5, 19, 0))
        m.box(f"wood_arm_{name}", [side * 4.5 - 1.25, 10, -1.25], [2.5, 9.5, 2.5])
        m.bone(f"glow_claw_{name}", arm, (side * 4.5, 19, 0))
        for k in (-0.8, 0, 0.8):
            m.seg(f"glow_claw_{name}", (side * 4.5 + k, 10.2, -0.8), (side * 4.5 + k * 1.3, 6.8, -2.2), 0.35, 0.35)
        root = (side * 2, 18, 2)
        wing = m.bone(f"swing_{name}", "body", root)
        m.bone(f"wood_swing_{name}", wing, root)
        m.bone(f"leaf_swingmem_{name}", wing, root)
        el, t1, t2, t3 = (side * 10, 25, 4), (side * 21, 25, 5), (side * 20, 14, 5), (side * 10, 11, 3)
        m.seg(f"wood_swing_{name}", root, el, 1.0, 1.0, 0.3)
        for t in (t1, t2, t3): m.seg(f"wood_swing_{name}", el, t, 0.5, 0.5, 0.2)
        for a, b in ((t1, t2), (t2, t3), (t3, root)):
            mid = tuple((a[i] + b[i]) / 2 for i in range(3))
            for f, wk in ((0.0, 0.4), (0.4, 0.75)):
                st = tuple(el[i] + (mid[i] - el[i]) * f for i in range(3))
                m.seg(f"leaf_swingmem_{name}", st, mid, math.dist(a, b) * wk, 0.25)
        anims[f"swing_{name}"] = {"rotation": [f"{S(600, 8)}", f"{-side}*({S(600, 28)} + 18)", f"{side}*{S(600, 10, 40)}"]}
        anims[f"arm_{name}"] = {"rotation": [f"-25 + {S(220, 10, side * 90)}", "0", f"{-side * 10}"]}
    m.write({
        "loop": loop(2, anims),
        "strike": {"loop": False, "animation_length": 0.45, "bones": {
            "arm_l": {"rotation": {"0.0": [-25, 0, -10], "0.12": [-160, 10, -20], "0.25": [-20, -25, -5], "0.45": [-25, 0, -10]}},
            "arm_r": {"rotation": {"0.0": [-25, 0, 10], "0.18": [-150, -10, 20], "0.32": [-15, 25, 5], "0.45": [-25, 0, 10]}},
            "body": {"rotation": {"0.0": [0, 0, 0], "0.2": [28, 0, 0], "0.45": [0, 0, 0]}},
            "swing_l": {"rotation": {"0.0": [0, -20, 0], "0.2": [0, -60, 20], "0.45": [0, -20, 0]}},
            "swing_r": {"rotation": {"0.0": [0, 20, 0], "0.2": [0, 60, -20], "0.45": [0, 20, 0]}}}}})


# ---------------------------------------------------------------- blood rain cloud (full size: radius about 6 blocks)
def cloud():
    """Rounded puffs of dark blood-red cloud (voxel balls), a darker belly, faint red glow dripping from below."""
    import random
    m = Model("night_cloud", (14, 4, 0))
    m.bone("cloud", pivot=(0, 0, 0))
    m.bone("leaf_cloud", "cloud")
    m.bone("wood_cloud", "cloud")
    m.bone("glow_cloud", "cloud")
    rnd = random.Random(11)
    for i in range(18):
        a = rnd.random() * math.tau
        d = math.sqrt(rnd.random()) * 70
        r = 13 + rnd.random() * 9 - d * 0.06
        x, z = d * math.cos(a), d * math.sin(a)
        y = (1 - d / 75) * 7 + rnd.random() * 3
        yy = -r + 2
        while yy < r * 0.8:
            w = 2 * math.sqrt(max(0.0, r * r - yy * yy))
            if w > 2:
                m.cen("leaf_cloud", (x, y + yy * 0.6, z), (w, 2.4, w), (0, 45 * (i % 2), 0))
            yy += 4
        m.cen("wood_cloud", (x, y - r * 0.6 + 0.5, z), (r * 1.5, 1.2, r * 1.5), (0, 22.5, 0))
        m.cen("glow_cloud", (x, y - r * 0.6 - 0.4, z), (r * 0.9, 0.3, r * 0.9), (0, 22.5, 0))
    m.write({"loop": loop(20, {"cloud": spin("y", 20), "leaf_cloud": {"scale": {"0.0": [1, 1, 1], "5.0": [1.02, 1.06, 1.02], "10.0": [1, 1, 1], "15.0": [1.02, 1.06, 1.02], "20.0": [1, 1, 1]}}})})


if __name__ == "__main__":
    for f in (scythe, slash, wave_model, bats, moon, chains, chainlink, stream, wings, servant, cloud): f()
    print("blood models written")
