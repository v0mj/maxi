"""Generates every Maxi texture: particles, skill icons, items, path emblems and boss skins.

Run: python tools/gen_textures.py   (writes into src/main/resources/assets/maxi/textures)
Everything is drawn large and downsampled so edges stay smooth, with blurred halos for glow.
"""
import math, os, random
from PIL import Image, ImageDraw, ImageFilter, ImageChops

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'maxi', 'textures')
SS = 8  # supersampling


def out(rel, img):
    p = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)


def rgb(h):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


# ---------------------------------------------------------------- particles
def radial(size, core, falloff, color=(255, 255, 255)):
    img = Image.new('RGBA', (size, size))
    px = img.load()
    c = (size - 1) / 2
    for y in range(size):
        for x in range(size):
            d = math.hypot(x - c, y - c) / c
            a = max(0.0, 1 - d) ** falloff
            if d < core:
                a = 1
            px[x, y] = color + (int(255 * min(1, a)),)
    return img


def particles():
    out('particle/glow.png', radial(32, 0.0, 2.2))
    sp = radial(16, 0.12, 3.5)
    out('particle/spark.png', sp)
    # soul wisp: a teardrop flame
    s = 32 * SS
    img = Image.new('RGBA', (s, s))
    d = ImageDraw.Draw(img)
    for i in range(40):
        t = i / 40
        r = s * 0.28 * (1 - t) + 2
        y = s * 0.72 - t * s * 0.55
        x = s / 2 + math.sin(t * 5) * s * 0.06 * t
        a = int(60 + 195 * (1 - t))
        d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 255, 255, a))
    img = img.filter(ImageFilter.GaussianBlur(s * 0.05)).resize((32, 32), Image.LANCZOS)
    out('particle/soul.png', img)
    # blood droplet: solid, slightly darker rim (tinted by the particle colour)
    s = 8 * SS
    img = Image.new('RGBA', (s, s))
    d = ImageDraw.Draw(img)
    d.ellipse([s * 0.12, s * 0.12, s * 0.88, s * 0.88], fill=(200, 200, 200, 255))
    d.ellipse([s * 0.25, s * 0.2, s * 0.55, s * 0.5], fill=(255, 255, 255, 255))
    out('particle/blood.png', img.resize((8, 8), Image.LANCZOS))
    # flash: soft core + faint ring
    f = radial(64, 0.0, 1.6)
    ring = Image.new('RGBA', (64, 64))
    rd = ImageDraw.Draw(ring)
    rd.ellipse([6, 6, 58, 58], outline=(255, 255, 255, 120), width=3)
    ring = ring.filter(ImageFilter.GaussianBlur(2))
    out('particle/flash.png', Image.alpha_composite(f, ring))


# ---------------------------------------------------------------- drawing kit (works in a 256x256 canvas)
class Pen:
    def __init__(self, size=256):
        self.s = size
        self.img = Image.new('RGBA', (size, size))
        self.d = ImageDraw.Draw(self.img)

    def P(self, x, y):
        return (x * self.s / 32, y * self.s / 32)

    def poly(self, pts, fill, outline=None, w=0):
        self.d.polygon([self.P(*p) for p in pts], fill=fill, outline=outline, width=int(w * self.s / 32) if w else 0)

    def ell(self, x, y, rx, ry, fill=None, outline=None, w=0):
        a, b = self.P(x - rx, y - ry), self.P(x + rx, y + ry)
        self.d.ellipse([a, b], fill=fill, outline=outline, width=int(w * self.s / 32) if w else 0)

    def line(self, pts, fill, w):
        self.d.line([self.P(*p) for p in pts], fill=fill, width=max(1, int(w * self.s / 32)), joint='curve')

    def arc(self, x, y, r, a0, a1, fill, w):
        a, b = self.P(x - r, y - r), self.P(x + r, y + r)
        self.d.arc([a, b], a0, a1, fill=fill, width=int(w * self.s / 32))

    def rect(self, x0, y0, x1, y1, fill, outline=None, w=0):
        self.d.rectangle([self.P(x0, y0), self.P(x1, y1)], fill=fill, outline=outline, width=int(w * self.s / 32) if w else 0)

    def cube(self, x, y, r, top, left, right):
        # isometric cube centred at x,y
        h = r * 0.58
        t = [(x, y - r), (x + r, y - r + h), (x, y - r + 2 * h), (x - r, y - r + h)]
        l = [(x - r, y - r + h), (x, y - r + 2 * h), (x, y + r), (x - r, y + r - h)]
        rr = [(x, y - r + 2 * h), (x + r, y - r + h), (x + r, y + r - h), (x, y + r)]
        self.poly(t, top); self.poly(l, left); self.poly(rr, right)

    def drop(self, x, y, r, fill):
        self.ell(x, y + r * 0.35, r, r, fill)
        self.poly([(x - r * 0.92, y + r * 0.1), (x, y - r * 1.6), (x + r * 0.92, y + r * 0.1)], fill)

    def skull(self, x, y, r, fill, hole):
        self.ell(x, y - r * 0.15, r, r * 0.9, fill)
        self.rect(x - r * 0.55, y + r * 0.4, x + r * 0.55, y + r * 1.0, fill)
        self.ell(x - r * 0.42, y, r * 0.28, r * 0.32, hole)
        self.ell(x + r * 0.42, y, r * 0.28, r * 0.32, hole)
        self.poly([(x, y + r * 0.25), (x - r * 0.12, y + r * 0.5), (x + r * 0.12, y + r * 0.5)], hole)
        for i in (-1, 0, 1):
            self.line([(x + i * r * 0.25, y + r * 0.62), (x + i * r * 0.25, y + r * 0.95)], hole, r * 0.08)

    def flame(self, x, y, r, fill):
        pts = []
        for i in range(25):
            t = i / 24 * math.pi * 2
            rr = r * (0.75 + 0.25 * math.sin(t * 3))
            px = x + math.sin(t) * rr * 0.8
            py = y + math.cos(t) * rr * 0.8
            if math.cos(t) < 0:
                py = y - (y - py) * 1.6
            pts.append((px, py))
        self.poly(pts, fill)

    def heart(self, x, y, r, fill):
        self.ell(x - r * 0.5, y - r * 0.2, r * 0.55, r * 0.55, fill)
        self.ell(x + r * 0.5, y - r * 0.2, r * 0.55, r * 0.55, fill)
        self.poly([(x - r * 1.03, y - r * 0.05), (x, y + r * 1.05), (x + r * 1.03, y - r * 0.05)], fill)

    def star(self, x, y, r, fill, n=5, inner=0.45):
        pts = []
        for i in range(n * 2):
            a = -math.pi / 2 + i * math.pi / n
            rr = r if i % 2 == 0 else r * inner
            pts.append((x + math.cos(a) * rr, y + math.sin(a) * rr))
        self.poly(pts, fill)

    def shield(self, x, y, r, fill, outline=None):
        self.poly([(x - r, y - r * 0.8), (x + r, y - r * 0.8), (x + r * 0.9, y + r * 0.2), (x, y + r * 1.1), (x - r * 0.9, y + r * 0.2)], fill, outline, 1 if outline else 0)

    def spiral(self, x, y, r, fill, w, turns=2.2):
        pts = []
        for i in range(80):
            t = i / 79
            a = t * turns * math.pi * 2
            pts.append((x + math.cos(a) * r * t, y + math.sin(a) * r * t))
        self.line(pts, fill, w)


def glowify(sym, color, strength=0.9):
    """Adds a blurred coloured halo behind a white/coloured symbol layer."""
    s = sym.size[0]
    alpha = sym.split()[3]
    halo = Image.new('RGBA', sym.size, color + (0,))
    halo.putalpha(alpha.filter(ImageFilter.GaussianBlur(s * 0.05)).point(lambda a: int(a * strength)))
    halo2 = Image.new('RGBA', sym.size, color + (0,))
    halo2.putalpha(alpha.filter(ImageFilter.GaussianBlur(s * 0.12)).point(lambda a: int(a * 0.6)))
    base = Image.alpha_composite(halo2, halo)
    return Image.alpha_composite(base, sym)


PATH_COL = {'earth': (0xE0, 0xB0, 0x60), 'blood': (0xFF, 0x22, 0x36), 'necro': (0x5C, 0xFF, 0xB4)}
PATH_DARK = {'earth': (40, 28, 14), 'blood': (36, 4, 8), 'necro': (6, 30, 24)}


def icon_bg(path, size=256):
    img = Image.new('RGBA', (size, size))
    px = img.load()
    c1 = PATH_DARK[path]
    c2 = mix(PATH_DARK[path], PATH_COL[path], 0.35)
    for y in range(size):
        for x in range(size):
            d = math.hypot(x - size / 2, y - size * 0.45) / (size * 0.72)
            col = mix(c2, c1, min(1, d))
            px[x, y] = col + (255,)
    return img


def symbol(id_, path):
    p = Pen()
    W = (255, 255, 255, 255)
    C = PATH_COL[path] + (255,)
    L = mix(PATH_COL[path], (255, 255, 255), 0.55) + (255,)
    D = mix(PATH_COL[path], (0, 0, 0), 0.55) + (255,)
    K = (20, 12, 10, 255)
    s = id_.split('_', 1)[1]
    if path == 'earth':
        top, left, right = (205, 180, 140, 255), (120, 96, 70, 255), (90, 70, 50, 255)
        if s == 'grasp':
            p.cube(10, 21, 4, top, left, right); p.cube(22, 16, 4.5, top, left, right); p.cube(15, 9, 3.5, top, left, right)
            for x in (10, 22, 15):
                p.line([(x, 29), (x, 25)], L, 1.2)
        elif s == 'shot':
            p.cube(20, 14, 6, top, left, right)
            for i, y in enumerate((10, 14, 18)):
                p.line([(4 + i, y), (11, y)], L, 1.4)
        elif s == 'spike':
            for i, (x, h) in enumerate(((7, 10), (13, 16), (19, 22), (25, 14))):
                p.poly([(x - 3, 28), (x, 28 - h), (x + 3, 28)], (150, 120, 90, 255) if i % 2 else (190, 160, 120, 255))
            p.rect(2, 27, 30, 29, (90, 70, 50, 255))
        elif s == 'barrage':
            for (x, y, r) in ((8, 10, 3), (16, 16, 3.5), (25, 9, 2.6), (12, 24, 2.6), (24, 22, 3)):
                p.cube(x, y, r, top, left, right)
        elif s == 'skin':
            p.shield(16, 15, 9, (150, 125, 95, 255), L)
            p.cube(16, 15, 4, top, left, right)
        elif s == 'wall':
            for row in range(4):
                for col in range(4):
                    off = 2 if row % 2 else 0
                    x0 = 3 + col * 7 + off - (2 if row % 2 else 0)
                    p.rect(x0, 8 + row * 5, x0 + 6, 12 + row * 5, (170 - row * 15, 140 - row * 12, 100 - row * 8, 255), K, 0.5)
        elif s == 'leap':
            p.rect(12, 20, 20, 30, (130, 105, 80, 255))
            p.poly([(16, 3), (24, 12), (19, 12), (19, 18), (13, 18), (13, 12), (8, 12)], L)
        elif s == 'tremor':
            for r in (4, 8, 12):
                p.arc(16, 22, r, 180, 360, C if r < 12 else L, 1.6)
            p.cube(16, 22, 3, top, left, right)
        elif s == 'meteor':
            p.line([(4, 4), (18, 18)], (255, 160, 60, 255), 5)
            p.line([(8, 3), (20, 15)], (255, 220, 120, 255), 2)
            p.ell(21, 21, 7, 7, (255, 120, 40, 255)); p.ell(21, 21, 4.5, 4.5, (255, 230, 150, 255))
        elif s == 'magma':
            p.cube(16, 19, 8, (255, 140, 40, 255), (170, 50, 10, 255), (120, 30, 10, 255))
            p.flame(16, 9, 5, (255, 220, 120, 255))
        elif s == 'gravity':
            p.spiral(16, 16, 12, (200, 160, 255, 255), 1.6)
            p.ell(16, 16, 3, 3, W)
        elif s.startswith('p_'):
            passive(p, s[2:], C, L, D, path)
    elif path == 'blood':
        R = (220, 20, 40, 255); DR = (120, 0, 12, 255)
        if s == 'slash':
            p.arc(14, 18, 12, 200, 340, R, 3.2); p.arc(14, 18, 12, 210, 330, L, 1.2)
            p.drop(26, 22, 2, R); p.drop(22, 27, 1.5, R)
        elif s == 'siphon':
            for (x, y) in ((5, 6), (27, 7), (6, 26), (26, 26)):
                p.drop(x, y, 2.2, R); p.line([(x, y), (16, 16)], (255, 120, 120, 160), 0.8)
            p.ell(16, 16, 4.5, 4.5, L)
        elif s == 'lance':
            p.poly([(4, 28), (24, 8), (27, 5), (26, 10), (6, 30)], R)
            p.poly([(22, 6), (29, 3), (26, 10)], L)
        elif s == 'shield':
            p.shield(16, 15, 10, R, L); p.drop(16, 15, 3.5, L)
        elif s == 'bind':
            for i in range(3):
                p.arc(16, 9 + i * 7, 9, 0, 360, R if i % 2 == 0 else L, 1.4)
            p.ell(16, 16, 3, 3, W)
        elif s == 'mist':
            for (x, y, r) in ((10, 18, 6), (19, 14, 7), (22, 22, 5), (13, 24, 4)):
                p.ell(x, y, r, r * 0.7, mix((150, 10, 20), (255, 90, 90), (x % 3) / 3) + (210,))
            p.line([(3, 9), (11, 9)], L, 1); p.line([(2, 13), (8, 13)], L, 1)
        elif s == 'frenzy':
            p.poly([(6, 10), (12, 20), (14, 10)], W); p.poly([(26, 10), (20, 20), (18, 10)], W)
            p.arc(16, 12, 12, 20, 160, R, 2.5)
            p.ell(10, 7, 2, 1.4, R); p.ell(22, 7, 2, 1.4, R)
        elif s == 'hemorrhage':
            p.star(16, 16, 13, R, 8, 0.4); p.ell(16, 16, 5, 5, L)
        elif s == 'exsanguinate':
            p.drop(16, 16, 8, R)
            for i in range(8):
                a = i * math.pi / 4
                p.line([(16 + math.cos(a) * 11, 17 + math.sin(a) * 11), (16 + math.cos(a) * 14.5, 17 + math.sin(a) * 14.5)], L, 1.4)
            p.ell(14, 17, 2.2, 2.6, (255, 200, 200, 255))
        elif s == 'geyser':
            p.poly([(12, 29), (14, 8), (18, 8), (20, 29)], R)
            for (x, y) in ((9, 8), (23, 7), (16, 3), (7, 14), (25, 14)):
                p.drop(x, y, 1.8, L)
            p.rect(4, 28, 28, 30, DR)
        elif s == 'heartsight':
            p.heart(16, 16, 10, R); p.ell(16, 15, 5, 3, W); p.ell(16, 15, 2, 2, K)
        elif s.startswith('p_'):
            passive(p, s[2:], C, L, D, path)
    else:
        B = (225, 230, 215, 255); G = (92, 255, 180, 255)
        if s == 'reap':
            p.line([(8, 29), (20, 5)], (150, 120, 90, 255), 1.6)
            p.poly([(20, 5), (5, 8), (2, 14), (10, 9), (19, 8)], B)
            p.arc(14, 14, 10, 200, 300, G, 1)
        elif s == 'raise':
            p.skull(16, 12, 7, B, K)
            p.rect(4, 26, 28, 29, (60, 70, 60, 255))
            for x in (8, 13, 19, 24):
                p.line([(x, 26), (x + 1, 21)], G, 1.2)
        elif s == 'bolt':
            p.flame(16, 18, 9, G); p.flame(16, 19, 5, (220, 255, 240, 255))
        elif s == 'sacrifice':
            p.skull(16, 18, 7, B, K)
            p.poly([(15, 2), (17, 2), (17, 12), (16, 14), (15, 12)], (220, 220, 240, 255))
            p.rect(12, 10, 20, 11, (170, 140, 80, 255))
        elif s == 'call':
            p.poly([(10, 22), (12, 9), (16, 5), (20, 9), (22, 22)], (200, 190, 150, 255))
            p.rect(8, 22, 24, 25, (170, 160, 120, 255)); p.ell(16, 27, 2, 2, G)
            p.arc(16, 15, 14, 300, 60, G, 1); p.arc(16, 15, 14, 120, 240, G, 1)
        elif s == 'curse':
            p.ell(16, 16, 11, 6, (40, 80, 40, 255), G, 1.2); p.ell(16, 16, 4, 4, G); p.ell(16, 16, 1.8, 1.8, K)
        elif s == 'cage':
            for x in range(6, 28, 5):
                p.line([(x, 4), (x, 28)], B, 1.8)
            p.rect(4, 3, 28, 5, B); p.rect(4, 27, 28, 29, B)
            p.skull(16, 16, 4, G, K)
        elif s == 'corpse_burst':
            p.star(16, 16, 14, G, 10, 0.5); p.skull(16, 16, 6, B, K)
        elif s == 'soulstorm':
            p.spiral(16, 16, 13, G, 1.8, 2.6); p.flame(16, 16, 3.5, (220, 255, 240, 255))
        elif s == 'lichveil':
            p.poly([(6, 28), (8, 10), (16, 3), (24, 10), (26, 28)], (40, 60, 55, 255), G)
            p.ell(13, 15, 1.6, 1.6, G); p.ell(19, 15, 1.6, 1.6, G)
        elif s == 'bossraise':
            p.skull(16, 18, 8, B, K)
            p.poly([(8, 11), (9, 4), (12, 8), (16, 3), (20, 8), (23, 4), (24, 11)], (255, 210, 80, 255))
        elif s.startswith('p_'):
            passive(p, s[2:], C, L, D, path)
    return p.img


def passive(p, s, C, L, D, path):
    W = (255, 255, 255, 255)
    p.ell(16, 16, 12, 12, None, D, 1.2)
    if s.startswith('stamina'):
        p.rect(7, 13, 25, 19, D); p.rect(7, 13, 21 if s.endswith('1') else 25, 19, C)
        p.poly([(15, 6), (11, 15), (16, 15), (13, 26), (21, 12), (16, 12), (19, 6)], W) if s.endswith('2') else None
    elif s.startswith('orbit'):
        p.cube(16, 16, 4, (205, 180, 140, 255), (120, 96, 70, 255), (90, 70, 50, 255))
        n = 3 if s.endswith('1') else 5
        for i in range(n):
            a = i * 2 * math.pi / n
            p.ell(16 + math.cos(a) * 10, 16 + math.sin(a) * 6, 1.8, 1.8, L)
    elif s == 'regen':
        p.rect(14, 8, 18, 24, C); p.rect(8, 14, 24, 18, C)
    elif s == 'power':
        p.star(16, 16, 10, C); p.star(16, 16, 5, W)
    elif s.startswith('pool'):
        p.poly([(11, 8), (21, 8), (21, 12), (25, 18), (24, 26), (8, 26), (7, 18), (11, 12)], D)
        p.poly([(8, 18), (24, 18), (24, 26), (8, 26)], C)
        if s.endswith('2'):
            p.rect(14, 2, 18, 7, L)
    elif s == 'bleed':
        p.drop(13, 17, 6, C); p.rect(21, 9, 23, 17, W); p.rect(18, 12, 26, 14, W)
    elif s == 'range':
        for a in range(0, 360, 90):
            r = math.radians(a)
            p.line([(16 + math.cos(r) * 4, 16 + math.sin(r) * 4), (16 + math.cos(r) * 11, 16 + math.sin(r) * 11)], C, 1.8)
        p.ell(16, 16, 3, 3, L)
    elif s == 'leech':
        p.heart(16, 17, 8, C); p.drop(16, 16, 2.4, W)
    elif s.startswith('minion'):
        if s == 'minionhp':
            p.heart(16, 18, 8, (220, 30, 50, 255)); p.skull(16, 16, 4, W, (20, 20, 20, 255))
        else:
            p.skull(14, 16, 6, (225, 230, 215, 255), (20, 20, 20, 255))
            p.rect(22, 8, 24, 16, C); p.rect(19, 11, 27, 13, C)
    elif s == 'souls':
        p.flame(16, 18, 8, C); p.flame(16, 19, 4, W)
    elif s == 'harvest':
        p.arc(16, 16, 9, 200, 340, W, 2.4); p.flame(16, 20, 4, C)


def skill_icons(ids):
    for id_ in ids:
        path = id_.split('_')[0]
        bg = icon_bg(path)
        sym = symbol(id_, path)
        g = glowify(sym, PATH_COL[path])
        img = Image.alpha_composite(bg, g)
        # inner vignette rim
        rim = Image.new('RGBA', img.size)
        rd = ImageDraw.Draw(rim)
        rd.rectangle([0, 0, 255, 255], outline=(0, 0, 0, 150), width=10)
        rim = rim.filter(ImageFilter.GaussianBlur(8))
        img = Image.alpha_composite(img, rim)
        out(f'gui/skill/{id_}.png', img.resize((32, 32), Image.LANCZOS))


# ---------------------------------------------------------------- items
def item(name, draw, glow=None):
    p = Pen()
    draw(p)
    img = p.img
    if glow:
        img = glowify(img, glow, 0.7)
    # dark outline for readability in inventories
    a = img.split()[3]
    ol = a.filter(ImageFilter.MaxFilter(17))
    outline = Image.new('RGBA', img.size, (12, 8, 10, 0))
    outline.putalpha(ol.point(lambda v: 200 if v > 40 else 0))
    img = Image.alpha_composite(outline, img)
    out(f'item/{name}.png', img.resize((32, 32), Image.LANCZOS))


def items():
    def grimoire(p):
        p.poly([(6, 6), (24, 4), (27, 26), (9, 29)], (70, 30, 90, 255))
        p.poly([(9, 29), (27, 26), (27, 28), (9, 31)], (230, 220, 200, 255))
        p.poly([(6, 6), (9, 29), (7, 30), (4, 7)], (50, 20, 70, 255))
        p.star(16.5, 16.5, 6, (255, 210, 120, 255), 6, 0.5)
        p.ell(16.5, 16.5, 8, 8, None, (255, 210, 120, 255), 0.8)
    item('grimoire', grimoire, (200, 140, 255))

    def mirror(p):
        p.line([(16, 20), (16, 30)], (150, 130, 110, 255), 2.4)
        p.ell(16, 12, 9, 10, (200, 190, 150, 255)); p.ell(16, 12, 7, 8, (150, 200, 255, 255))
        p.poly([(12, 8), (15, 6), (11, 14)], (240, 250, 255, 255))
    item('oblivion_mirror', mirror, (150, 200, 255))

    def heart2(p):
        p.heart(16, 16, 11, (170, 10, 25, 255)); p.heart(15, 15, 7, (230, 40, 55, 255))
        p.line([(18, 5), (21, 1)], (120, 10, 20, 255), 2); p.line([(13, 5), (11, 1)], (120, 10, 20, 255), 2)
        p.ell(12, 12, 2, 1.5, (255, 160, 170, 255))
    item('second_heart', heart2, (255, 40, 60))

    def scroll(col):
        def f(p):
            p.rect(6, 8, 26, 24, (225, 205, 160, 255))
            p.ell(6, 16, 3, 8, (200, 175, 130, 255)); p.ell(26, 16, 3, 8, (200, 175, 130, 255))
            for y in (12, 15, 18):
                p.line([(10, y), (22, y)], (130, 100, 70, 255), 0.6)
            p.ell(16, 22, 4, 4, col + (255,))
        return f
    for n, path in (('earth_magma', 'earth'), ('earth_gravity', 'earth'), ('blood_geyser', 'blood'), ('blood_heartsight', 'blood'), ('necro_soulstorm', 'necro'), ('necro_lichveil', 'necro')):
        item('scroll_' + n, scroll(PATH_COL[path]), PATH_COL[path])

    def earth_heart(p):
        p.poly([(16, 3), (27, 12), (22, 28), (10, 28), (5, 12)], (110, 150, 60, 255))
        p.poly([(16, 3), (22, 12), (16, 20), (10, 12)], (190, 230, 120, 255))
    item('earth_heart', earth_heart, PATH_COL['earth'])

    def chalice(p):
        p.poly([(6, 5), (26, 5), (22, 16), (10, 16)], (230, 190, 70, 255))
        p.ell(16, 6, 10, 2.5, (150, 0, 20, 255))
        p.rect(14.5, 16, 17.5, 25, (210, 170, 60, 255)); p.ell(16, 27, 7, 2.5, (230, 190, 70, 255))
    item('blood_chalice', chalice, PATH_COL['blood'])

    def bell(p):
        p.poly([(9, 24), (10, 11), (16, 5), (22, 11), (23, 24)], (220, 215, 190, 255))
        p.rect(7, 24, 25, 27, (200, 195, 170, 255)); p.ell(16, 29, 2.2, 2.2, PATH_COL['necro'] + (255,))
        p.skull(16, 15, 3.5, (120, 120, 110, 255), PATH_COL['necro'] + (255,))
    item('death_bell', bell, PATH_COL['necro'])

    def primordial(p):
        p.poly([(16, 2), (28, 16), (16, 30), (4, 16)], (60, 50, 70, 255))
        p.poly([(16, 6), (24, 16), (16, 16)], PATH_COL['earth'] + (255,))
        p.poly([(24, 16), (16, 26), (16, 16)], PATH_COL['blood'] + (255,))
        p.poly([(16, 26), (8, 16), (16, 16)], PATH_COL['necro'] + (255,))
        p.poly([(8, 16), (16, 6), (16, 16)], (220, 200, 255, 255))
    item('primordial_stone', primordial, (200, 150, 255))

    def core(p):
        p.cube(16, 16, 12, (130, 120, 110, 255), (80, 74, 70, 255), (60, 55, 52, 255))
        p.ell(16, 17, 5, 5, (255, 200, 90, 255)); p.ell(16, 17, 2.5, 2.5, (255, 250, 210, 255))
    item('stone_core', core, PATH_COL['earth'])

    def rose(p):
        p.line([(16, 30), (16, 14)], (40, 110, 40, 255), 1.6)
        p.poly([(16, 22), (22, 18), (17, 20)], (50, 130, 50, 255))
        for r, c in ((8, (140, 0, 20)), (6, (200, 10, 35)), (3.5, (255, 50, 70))):
            p.ell(16, 11, r, r * 0.85, c + (255,))
    item('blood_rose', rose, PATH_COL['blood'])

    def crown(p):
        p.poly([(4, 24), (5, 10), (10, 16), (16, 6), (22, 16), (27, 10), (28, 24)], (225, 225, 205, 255))
        p.rect(4, 23, 28, 27, (200, 195, 175, 255))
        for x in (10, 16, 22):
            p.ell(x, 25, 1.6, 1.6, PATH_COL['necro'] + (255,))
    item('bone_crown', crown, PATH_COL['necro'])


# ---------------------------------------------------------------- path emblems (64x64)
def emblems():
    for path in ('earth', 'blood', 'necro'):
        p = Pen(512)
        C = PATH_COL[path] + (255,)
        L = mix(PATH_COL[path], (255, 255, 255), 0.5) + (255,)
        p.ell(16, 16, 15, 15, None, C, 0.9)
        p.ell(16, 16, 13, 13, None, L, 0.4)
        if path == 'earth':
            p.cube(16, 17, 8, (205, 180, 140, 255), (120, 96, 70, 255), (90, 70, 50, 255))
            p.cube(9, 8, 2.6, (205, 180, 140, 255), (120, 96, 70, 255), (90, 70, 50, 255))
            p.cube(24, 9, 2.2, (205, 180, 140, 255), (120, 96, 70, 255), (90, 70, 50, 255))
        elif path == 'blood':
            p.drop(16, 17, 8, (200, 15, 35, 255)); p.ell(13, 17, 2.5, 3, (255, 160, 160, 255))
        else:
            p.skull(16, 14, 8, (225, 230, 215, 255), (10, 30, 24, 255))
        img = glowify(p.img, PATH_COL[path])
        out(f'gui/path/{path}.png', img.resize((64, 64), Image.LANCZOS))


# ---------------------------------------------------------------- skins (box UV painting)
def box(px, u, v, w, h, d, face_fn):
    faces = {
        'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d),
        'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
        'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h),
    }
    for name, (x0, y0, fw, fh) in faces.items():
        for y in range(fh):
            for x in range(fw):
                c = face_fn(name, x, y, fw, fh)
                if c is not None:
                    px[x0 + x, y0 + y] = c


def noise(c, k=10, a=255):
    return tuple(max(0, min(255, c[i] + random.randint(-k, k))) for i in range(3)) + (a,)


def countess():
    random.seed(4)
    img = Image.new('RGBA', (64, 64)); glow = Image.new('RGBA', (64, 64))
    px, gx = img.load(), glow.load()
    skin, hair, dress, trim = (232, 214, 210), (22, 10, 16), (110, 8, 22), (210, 170, 70)

    def head(f, x, y, w, h):
        if f == 'front':
            if y < 2: return noise(hair, 6)
            if y in (3, 4) and x in (1, 2, 5, 6):
                gx[8 + x, 8 + y] = (255, 40, 50, 255)
                return (180, 0, 20, 255)
            if y == 6 and 2 <= x <= 5: return (140, 10, 30, 255)
            return noise(skin, 5)
        if f == 'top': return noise(hair, 6)
        if f == 'back': return noise(hair, 6)
        return noise(hair, 6) if y < 5 else noise(skin, 5)
    box(px, 0, 0, 8, 8, 8, head)
    # hat layer: long hair falling back + small gold circlet
    def hat(f, x, y, w, h):
        if f in ('back', 'left', 'right'): return noise(hair, 8)
        if f == 'front' and y == 1: return trim + (255,)
        if f == 'top': return noise(hair, 8)
        return None
    box(px, 32, 0, 8, 8, 8, hat)

    def body(f, x, y, w, h):
        if f == 'front':
            if y < 2 and 2 <= x <= 5: return noise(skin, 5)
            if x in (3, 4) and y > 1: return trim + (255,) if y % 3 == 0 else noise(dress, 8)
            if y == 5: return trim + (255,)
        if f == 'front' and y > 6 and random.random() < 0.08:
            gx[20 + x, 20 + y] = (255, 30, 40, 180)
        return noise(dress, 10)
    box(px, 16, 16, 8, 12, 4, body)

    def arm(f, x, y, w, h):
        if y >= 10: return noise(skin, 5)
        if y == 9: return trim + (255,)
        return noise(dress, 10)
    box(px, 40, 16, 4, 12, 4, arm)

    def leg(f, x, y, w, h):
        return noise(mix(dress, (40, 0, 8), 0.4), 8) if y < 10 else noise((30, 10, 14), 5)
    box(px, 0, 16, 4, 12, 4, leg)
    out('entity/blood_countess.png', img)
    out('entity/blood_countess_glow.png', glow)


def urgrund():
    random.seed(9)
    img = Image.new('RGBA', (64, 64)); glow = Image.new('RGBA', (64, 64))
    px, gx = img.load(), glow.load()
    stone = (58, 52, 64)
    cracks = set()
    for _ in range(140):
        cracks.add((random.randint(0, 63), random.randint(0, 63)))

    def paint(ox, oy):
        def f(face, x, y, w, h):
            X, Y = ox + x, oy + y
            g = random.random()
            c = noise(stone, 12)
            if (X, Y) in cracks or (face == 'front' and (x + y) % 7 == 0 and g < 0.4):
                gx[X, Y] = (255, 255, 255, 230)
                return (30, 26, 34, 255)
            return c
        return f
    box(px, 0, 0, 8, 8, 8, paint(0, 0))
    # eyes
    for x in (9, 10, 13, 14):
        gx[x, 12] = (255, 255, 255, 255); px[x, 12] = (20, 20, 20, 255)
    box(px, 16, 16, 8, 12, 4, paint(16, 16))
    box(px, 40, 16, 4, 12, 4, paint(40, 16))
    box(px, 0, 16, 4, 12, 4, paint(0, 16))
    # chest core
    for y in range(22, 26):
        for x in range(22, 26):
            gx[x, y] = (255, 255, 255, 255)
    out('entity/urgrund.png', img)
    out('entity/urgrund_glow.png', glow)


def king_eyes():
    img = Image.new('RGBA', (64, 32))
    px = img.load()
    for x, y in ((9, 12), (10, 12), (13, 12), (14, 12), (9, 13), (14, 13)):
        px[x, y] = (120, 255, 200, 255)
    out('entity/bone_king_eyes.png', img)


SKILLS = [
    'earth_grasp', 'earth_shot', 'earth_spike', 'earth_barrage', 'earth_skin', 'earth_wall', 'earth_leap', 'earth_tremor',
    'earth_p_stamina1', 'earth_p_orbit1', 'earth_p_regen', 'earth_p_stamina2', 'earth_p_orbit2', 'earth_p_power',
    'earth_meteor', 'earth_magma', 'earth_gravity',
    'blood_slash', 'blood_siphon', 'blood_lance', 'blood_shield', 'blood_bind', 'blood_mist', 'blood_frenzy', 'blood_hemorrhage',
    'blood_p_pool1', 'blood_p_bleed', 'blood_p_range', 'blood_p_leech', 'blood_p_pool2', 'blood_p_power',
    'blood_exsanguinate', 'blood_geyser', 'blood_heartsight',
    'necro_reap', 'necro_raise', 'necro_bolt', 'necro_sacrifice', 'necro_call', 'necro_curse', 'necro_cage', 'necro_corpse_burst',
    'necro_p_minion1', 'necro_p_souls', 'necro_p_harvest', 'necro_p_minionhp', 'necro_p_minion2', 'necro_p_power',
    'necro_bossraise', 'necro_soulstorm', 'necro_lichveil',
]

if __name__ == '__main__':
    particles()
    # skill icons are vanilla items now (SkillIcons.java)
    items()
    # path emblems replaced by vanilla items
    countess()
    urgrund()
    king_eyes()
    print('textures written to', os.path.abspath(ROOT))
